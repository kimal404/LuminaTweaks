package com.luminatweaks.gamedeck

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.luminatweaks.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal data class GameDeckRecordNotice(
    val key: Long,
    val message: String,
    val icon: String
)

internal data class GameDeckRecordSessionState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val isSaving: Boolean = false,
    val elapsedSec: Int = 0,
    val notice: GameDeckRecordNotice? = null
)

class GameDeckRecordService : Service() {

    companion object {
        private const val TAG = "GameDeckRecordService"
        private const val NOTIFICATION_ID = 4072
        private const val CHANNEL_ID = "lumina_gamedeck_record"
        private const val AAC_SAMPLES_PER_FRAME = 1024L
        private const val AUDIO_FORMAT_TIMEOUT_MS = 1_200L
        private const val VIDEO_EOS_TIMEOUT_MS = 2_500L
        private const val MAX_PENDING_VIDEO_SAMPLES = 240
        private const val MIN_PTS_STEP_US = 1_000L
        private const val ROOT_SEGMENT_LIMIT_SEC = 175
        private const val ROOT_TMP_DIR = "/data/local/tmp"

        const val ACTION_START = "com.luminatweaks.gamedeck.RECORD_START"
        const val ACTION_TOGGLE_PAUSE = "com.luminatweaks.gamedeck.RECORD_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.luminatweaks.gamedeck.RECORD_STOP"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_ROOT_ONLY = "extra_root_only"
        private const val EXTRA_QUALITY = "extra_quality"
        private const val EXTRA_FPS = "extra_fps"
        private const val EXTRA_BITRATE = "extra_bitrate"
        private const val EXTRA_AUDIO = "extra_audio"
        private const val EXTRA_TARGET_WIDTH = "extra_target_width"
        private const val EXTRA_TARGET_HEIGHT = "extra_target_height"

        private val _sessionState = MutableStateFlow(GameDeckRecordSessionState())
        internal val sessionState: StateFlow<GameDeckRecordSessionState> = _sessionState.asStateFlow()

        internal fun isRootScreenRecordAvailable(): Boolean {
            return try {
                val proc = ProcessBuilder("su", "-c", "test -x /system/bin/screenrecord && echo ok")
                    .redirectErrorStream(true)
                    .start()
                if (!proc.waitFor(2, TimeUnit.SECONDS)) {
                    proc.destroyForcibly()
                    return false
                }
                val out = proc.inputStream.bufferedReader().use { it.readText() }.trim()
                proc.exitValue() == 0 && out == "ok"
            } catch (_: Exception) {
                false
            }
        }

        internal fun startRecording(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            config: ScreenRecordConfig,
            targetWidth: Int = 0,
            targetHeight: Int = 0
        ) {
            val intent = Intent(context, GameDeckRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
                putExtra(EXTRA_ROOT_ONLY, false)
                putExtra(EXTRA_QUALITY, config.quality.key)
                putExtra(EXTRA_FPS, config.fps)
                putExtra(EXTRA_BITRATE, config.bitrateMbps)
                putExtra(EXTRA_AUDIO, config.audioMode.key)
                putExtra(EXTRA_TARGET_WIDTH, targetWidth)
                putExtra(EXTRA_TARGET_HEIGHT, targetHeight)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        internal fun startRecordingRootOnly(
            context: Context,
            config: ScreenRecordConfig,
            targetWidth: Int = 0,
            targetHeight: Int = 0
        ) {
            val intent = Intent(context, GameDeckRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ROOT_ONLY, true)
                putExtra(EXTRA_QUALITY, config.quality.key)
                putExtra(EXTRA_FPS, config.fps)
                putExtra(EXTRA_BITRATE, config.bitrateMbps)
                putExtra(EXTRA_AUDIO, config.audioMode.key)
                putExtra(EXTRA_TARGET_WIDTH, targetWidth)
                putExtra(EXTRA_TARGET_HEIGHT, targetHeight)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        internal fun togglePause(context: Context) {
            if (!_sessionState.value.isRecording) return
            val intent = Intent(context, GameDeckRecordService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
            runCatching { context.startService(intent) }
        }

        internal fun stopRecording(context: Context) {
            if (!_sessionState.value.isRecording) return
            val intent = Intent(context, GameDeckRecordService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        internal fun emitNotice(message: String, icon: String = "info") {
            _sessionState.update {
                it.copy(
                    notice = GameDeckRecordNotice(
                        key = System.currentTimeMillis(),
                        message = message,
                        icon = icon
                    )
                )
            }
        }
    }

    private enum class RecordBackend {
        ROOT_ENGINE,
        ROOT_SCREENRECORD,
        MEDIACODEC_PROJECTION
    }

    private sealed interface MuxEvent {
        data class VideoFormat(val format: MediaFormat) : MuxEvent
        data class AudioFormat(val format: MediaFormat) : MuxEvent
        data class VideoSample(val data: ByteArray, val ptsUs: Long, val isKeyFrame: Boolean) : MuxEvent
        data class AudioSample(val data: ByteArray) : MuxEvent
        data object AudioUnavailable : MuxEvent
        data object CheckStart : MuxEvent
        data object Finish : MuxEvent
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var activeBackend = RecordBackend.MEDIACODEC_PROJECTION
    private val rootEngineClient by lazy { GameDeckRecordRootClient(this) }
    private var rootEngineOutputPath = ""
    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoCodec: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var audioCapture: GameDeckAudioCapture? = null
    private var videoDrainThread: Thread? = null
    private var muxerThread: Thread? = null
    private var muxerQueue: LinkedBlockingQueue<MuxEvent>? = null

    private val rootLock = Any()
    private val rootLocalSegments = CopyOnWriteArrayList<File>()
    private var rootSessionId = ""
    private var rootSegmentIndex = 0
    private var rootUseSizeFlag = true
    private var rootTargetWidth = 0
    private var rootTargetHeight = 0
    private var rootBitrateBps = 8_000_000
    private var rootRemotePidFile = ""
    private var rootCurrentRemotePath = ""
    private var rootCurrentProcess: java.lang.Process? = null
    private var rootSupervisorThread: Thread? = null
    private var tempAudioFile: File? = null
    private var rootAudioMuxStarted = false

    private var tempOutputFile: File? = null
    private var timerJob: Job? = null
    private var accumulatedMs = 0L
    private var segmentStartMs = 0L
    private var activeQualityLabel = "1080p"
    private var activeFps = 60

    private val starting = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)
    private val muxWriteFailed = AtomicBoolean(false)

    @Volatile
    private var recordingActive = false

    @Volatile
    private var paused = false

    @Volatile
    private var awaitingResumeKeyFrame = false

    @Volatile
    private var muxStartedWithVideo = false

    @Volatile
    private var destroyed = false

    @Volatile
    private var videoSamplesWritten = 0L

    @Volatile
    private var audioSamplesWritten = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_TOGGLE_PAUSE -> handleTogglePause()
            ACTION_STOP -> handleStop()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (recordingActive || _sessionState.value.isSaving || !starting.compareAndSet(false, true)) return

        val rootOnly = intent.getBooleanExtra(EXTRA_ROOT_ONLY, false)
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (!rootOnly && (resultCode == 0 || resultData == null)) {
            starting.set(false)
            stopSelf()
            return
        }

        val quality = ScreenRecordQuality.fromKey(intent.getStringExtra(EXTRA_QUALITY))
        val requestedFps = intent.getIntExtra(EXTRA_FPS, 60).let { if (it in RECORD_FPS_OPTIONS) it else 60 }
        val bitrateMbps = intent.getIntExtra(EXTRA_BITRATE, 8).coerceIn(4, 16)
        val requestedAudio = ScreenRecordAudioMode.fromKey(intent.getStringExtra(EXTRA_AUDIO))
        var hasAudioPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (rootOnly && requestedAudio.needsRecordAudioPermission && !hasAudioPerm) {
            runCatching {
                ProcessBuilder("su", "-c", "pm grant $packageName android.permission.RECORD_AUDIO")
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(2, TimeUnit.SECONDS)
            }
            hasAudioPerm = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        }
        val effectiveAudio = if (!rootOnly && requestedAudio.needsRecordAudioPermission && !hasAudioPerm) {
            ScreenRecordAudioMode.OFF
        } else {
            requestedAudio
        }

        try {
            val notification = buildNotification(deckText(this, "Menyiapkan rekaman...", "Preparing recording..."))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fgType = if (rootOnly) {
                    when {
                        effectiveAudio.usesMic && hasAudioPerm -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                        else -> 0
                    }
                } else {
                    var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    if (effectiveAudio != ScreenRecordAudioMode.OFF && hasAudioPerm) {
                        type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    }
                    type
                }
                if (fgType != 0) {
                    startForeground(NOTIFICATION_ID, notification, fgType)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            val projection: MediaProjection? = if (!rootOnly && resultData != null) {
                val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val mp = mpManager.getMediaProjection(resultCode, resultData)
                if (mp == null) {
                    emitNotice(deckText(this, "Gagal memulai izin rekam layar", "Failed to start screen record permission"), "error")
                    cleanupAndStop()
                    return
                }
                mediaProjection = mp
                val callback = object : MediaProjection.Callback() {
                    override fun onStop() {
                        if (recordingActive && !stopping.get()) {
                            stopAndSaveRecording()
                        }
                    }
                }
                projectionCallback = callback
                mp.registerCallback(callback, Handler(Looper.getMainLooper()))
                mp
            } else {
                null
            }

            val preW = intent.getIntExtra(EXTRA_TARGET_WIDTH, 0)
            val preH = intent.getIntExtra(EXTRA_TARGET_HEIGHT, 0)
            serviceScope.launch {
                try {
                    // Let translucent permission activity finish dismissing so display.rotation matches the game.
                    delay(if (rootOnly) 80L else 220L)

                    val (targetWidth, targetHeight) = if (preW >= 320 && preH >= 320) {
                        (preW and 15.inv()).coerceAtLeast(320) to (preH and 15.inv()).coerceAtLeast(320)
                    } else {
                        GameDeckCodecHelper.resolveTargetSize(
                            this@GameDeckRecordService,
                            quality.maxShortSide
                        )
                    }
                    val densityDpi = resources.displayMetrics.densityDpi
                    val bitrateBps = bitrateMbps * 1_000_000
                    val outFile = File(cacheDir, "lumina_rec_${System.currentTimeMillis()}.mp4")
                    if (outFile.exists()) outFile.delete()
                    tempOutputFile = outFile
                    activeQualityLabel = quality.label
                    activeFps = requestedFps

                    Log.i(
                        TAG,
                        "Preparing record rootOnly=$rootOnly pre=${preW}x${preH} ${GameDeckCodecHelper.describeDisplay(this@GameDeckRecordService)} target=${targetWidth}x${targetHeight} fps=$requestedFps bitrate=${bitrateMbps}Mbps audio=$effectiveAudio"
                    )

                    stopRequested.set(false)
                    stopping.set(false)
                    muxWriteFailed.set(false)
                    muxStartedWithVideo = false
                    paused = false
                    awaitingResumeKeyFrame = false
                    videoSamplesWritten = 0L
                    audioSamplesWritten = 0L

                    var started = false
                    val rootAvailable = isRootScreenRecordAvailable()
                    if (rootAvailable) {
                        val engineOut = "$ROOT_TMP_DIR/lumina_eng_${System.currentTimeMillis()}.mp4"
                        rootEngineOutputPath = engineOut
                        val engineRes = rootEngineClient.startSession(
                            width = targetWidth,
                            height = targetHeight,
                            fps = requestedFps,
                            bitrateBps = bitrateBps,
                            audioModeKey = effectiveAudio.key,
                            outputPath = engineOut
                        )
                        if (engineRes.ok) {
                            activeBackend = RecordBackend.ROOT_ENGINE
                            activeFps = engineRes.actualFps.coerceAtLeast(30)
                            started = true
                            Log.i(
                                TAG,
                                "backend=ROOT_ENGINE encoder=${engineRes.encoderName} size=${targetWidth}x${targetHeight} fps=$activeFps internalOk=${engineRes.internalAudioOk} micOk=${engineRes.micAudioOk}"
                            )
                            if (effectiveAudio.usesInternal && !engineRes.internalAudioOk) {
                                Log.w(TAG, "ROOT_ENGINE internal audio unavailable on this ROM")
                                emitNotice(
                                    deckText(
                                        this@GameDeckRecordService,
                                        "Audio internal tidak didukung ROM ini",
                                        "Internal audio unavailable on this ROM"
                                    ),
                                    "info"
                                )
                            } else if (activeFps < requestedFps) {
                                emitNotice(
                                    deckText(
                                        this@GameDeckRecordService,
                                        "${requestedFps} FPS tidak didukung · Pakai ${activeFps} FPS",
                                        "${requestedFps} FPS unsupported · Using ${activeFps} FPS"
                                    ),
                                    "info"
                                )
                            }
                        } else {
                            Log.w(TAG, "ROOT_ENGINE unavailable (${engineRes.error}); falling back to ROOT_SCREENRECORD")
                            rootEngineOutputPath = ""
                            runCatching { rootEngineClient.shutdown() }
                        }
                    }

                    if (!started && rootAvailable) {
                        val srAudio = if (projection == null && effectiveAudio.usesInternal) {
                            if (effectiveAudio == ScreenRecordAudioMode.INTERNAL_AND_MIC && hasAudioPerm) {
                                ScreenRecordAudioMode.MIC
                            } else {
                                ScreenRecordAudioMode.OFF
                            }
                        } else {
                            effectiveAudio
                        }
                        started = startRootScreenRecord(
                            targetWidth = targetWidth,
                            targetHeight = targetHeight,
                            bitrateBps = bitrateBps,
                            effectiveAudio = srAudio,
                            projection = projection
                        )
                        if (started) {
                            Log.i(TAG, "backend=ROOT_SCREENRECORD size=${targetWidth}x${targetHeight} audio=$srAudio")
                        }
                    }

                    if (!started) {
                        if (projection != null) {
                            Log.w(TAG, "Root backends unavailable or failed; falling back to MEDIACODEC_PROJECTION")
                            cleanupRootArtifacts()
                            startMediaCodecProjection(
                                projection = projection,
                                quality = quality,
                                targetWidth = targetWidth,
                                targetHeight = targetHeight,
                                densityDpi = densityDpi,
                                requestedFps = requestedFps,
                                bitrateMbps = bitrateMbps,
                                bitrateBps = bitrateBps,
                                effectiveAudio = effectiveAudio,
                                outFile = outFile
                            )
                            Log.i(TAG, "backend=MEDIACODEC_PROJECTION size=${targetWidth}x${targetHeight} fps=$activeFps")
                            started = true
                        } else {
                            throw IllegalStateException("Root screen record failed")
                        }
                    }

                    if (started) {
                        accumulatedMs = 0L
                        segmentStartMs = SystemClock.elapsedRealtime()
                        recordingActive = true
                        _sessionState.update {
                            it.copy(
                                isRecording = true,
                                isPaused = false,
                                isSaving = false,
                                elapsedSec = 0
                            )
                        }
                        val notifDetail = if (activeBackend == RecordBackend.ROOT_SCREENRECORD) "$activeQualityLabel" else "$activeQualityLabel · $activeFps FPS"
                        updateNotification(
                            deckText(
                                this@GameDeckRecordService,
                                "Merekam $notifDetail",
                                "Recording $notifDetail"
                            )
                        )
                        startTimerLoop()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start screen recording", e)
                    emitNotice(
                        deckText(
                            this@GameDeckRecordService,
                            "Gagal mulai rekam: ${(e.message ?: "error").take(38)}",
                            "Failed to start recording: ${(e.message ?: "error").take(38)}"
                        ),
                        "error"
                    )
                    cleanupAndStop()
                } finally {
                    starting.set(false)
                }
            }
        } catch (e: Exception) {
            starting.set(false)
            Log.e(TAG, "Failed to initialize foreground service", e)
            emitNotice(
                deckText(
                    this,
                    "Gagal mulai rekam: ${(e.message ?: "error").take(38)}",
                    "Failed to start recording: ${(e.message ?: "error").take(38)}"
                ),
                "error"
            )
            cleanupAndStop()
        }
    }

    private fun startMediaCodecProjection(
        projection: MediaProjection,
        quality: ScreenRecordQuality,
        targetWidth: Int,
        targetHeight: Int,
        densityDpi: Int,
        requestedFps: Int,
        bitrateMbps: Int,
        bitrateBps: Int,
        effectiveAudio: ScreenRecordAudioMode,
        outFile: File
    ) {
        activeBackend = RecordBackend.MEDIACODEC_PROJECTION
        val (codec, surface, actualFps) = prepareVideoEncoder(
            width = targetWidth,
            height = targetHeight,
            preferredFps = requestedFps,
            bitrateBps = bitrateBps
        )
        videoCodec = codec
        inputSurface = surface
        activeQualityLabel = quality.label
        activeFps = actualFps

        Log.i(
            TAG,
            "Starting MediaCodec record encoder=${codec.name} size=${targetWidth}x${targetHeight} fps=$actualFps bitrate=${bitrateMbps}Mbps audio=$effectiveAudio"
        )

        val queue = LinkedBlockingQueue<MuxEvent>(320)
        muxerQueue = queue
        val expectAudio = effectiveAudio != ScreenRecordAudioMode.OFF

        startMuxerWriter(queue, outFile, expectAudio)
        // Start the encoder before creating the VirtualDisplay so early frames land on an active input surface.
        codec.start()
        startVideoDrainThread(codec, queue, actualFps)

        if (expectAudio) {
            val capture = GameDeckAudioCapture(
                mediaProjection = projection,
                mode = effectiveAudio,
                onFormatReady = { fmt ->
                    queue.offer(MuxEvent.AudioFormat(fmt))
                },
                onEncodedSample = { data, _ ->
                    if (!stopRequested.get()) {
                        queue.offer(MuxEvent.AudioSample(data), 50L, TimeUnit.MILLISECONDS)
                    }
                }
            )
            if (capture.start()) {
                audioCapture = capture
            } else {
                Log.w(TAG, "Audio capture unavailable; continuing video-only")
                queue.offer(MuxEvent.AudioUnavailable)
            }
        }

        virtualDisplay = projection.createVirtualDisplay(
            "LuminaGameDeckRecord",
            targetWidth,
            targetHeight,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            surface,
            null,
            null
        )
        if (virtualDisplay == null) {
            throw IllegalStateException("VirtualDisplay unavailable")
        }

        if (actualFps < requestedFps) {
            emitNotice(
                deckText(
                    this,
                    "${requestedFps} FPS tidak didukung · Pakai ${actualFps} FPS",
                    "${requestedFps} FPS unsupported · Using ${actualFps} FPS"
                ),
                "info"
            )
        }
    }

    private fun startRootScreenRecord(
        targetWidth: Int,
        targetHeight: Int,
        bitrateBps: Int,
        effectiveAudio: ScreenRecordAudioMode,
        projection: MediaProjection?
    ): Boolean {
        activeBackend = RecordBackend.ROOT_SCREENRECORD
        rootSessionId = System.currentTimeMillis().toString()
        rootSegmentIndex = 0
        rootLocalSegments.clear()
        rootTargetWidth = targetWidth
        rootTargetHeight = targetHeight
        rootBitrateBps = bitrateBps
        rootUseSizeFlag = true
        rootRemotePidFile = "$ROOT_TMP_DIR/lumina_sr_${rootSessionId}.pid"
        rootAudioMuxStarted = false

        // Attempt segment 0 with --size first; if the ROM rejects --size, retry once without it.
        var ok = startRootSegmentLocked(useSize = true)
        if (ok) {
            Thread.sleep(900L)
            if (!isRootSegmentHealthyLocked()) {
                Log.w(TAG, "Root screenrecord --size ${targetWidth}x${targetHeight} exited early; retrying without --size")
                stopCurrentRootSegmentLocked(pullSegment = false)
                rootUseSizeFlag = false
                ok = startRootSegmentLocked(useSize = false)
                if (ok) {
                    Thread.sleep(700L)
                    if (!isRootSegmentHealthyLocked()) {
                        Log.w(TAG, "Root screenrecord retry without --size also failed")
                        stopCurrentRootSegmentLocked(pullSegment = false)
                        ok = false
                    }
                }
            }
        }
        if (!ok) return false

        Log.i(
            TAG,
            "Root screenrecord started session=$rootSessionId useSize=$rootUseSizeFlag size=${targetWidth}x${targetHeight} bitrate=$bitrateBps audio=$effectiveAudio"
        )

        // Start audio capture alongside root video (no VirtualDisplay is created on MediaProjection).
        val expectAudio = effectiveAudio != ScreenRecordAudioMode.OFF
        if (expectAudio) {
            val aFile = File(cacheDir, "lumina_aud_${rootSessionId}.m4a")
            if (aFile.exists()) aFile.delete()
            tempAudioFile = aFile
            val queue = LinkedBlockingQueue<MuxEvent>(320)
            muxerQueue = queue
            startAudioFileMuxer(queue, aFile)

            val capture = GameDeckAudioCapture(
                mediaProjection = projection,
                mode = effectiveAudio,
                onFormatReady = { fmt ->
                    queue.offer(MuxEvent.AudioFormat(fmt))
                },
                onEncodedSample = { data, _ ->
                    if (!stopRequested.get()) {
                        queue.offer(MuxEvent.AudioSample(data), 50L, TimeUnit.MILLISECONDS)
                    }
                }
            )
            if (capture.start()) {
                audioCapture = capture
            } else {
                Log.w(TAG, "Audio capture unavailable in root screenrecord mode; continuing video-only")
                queue.offer(MuxEvent.Finish)
                runCatching { muxerThread?.join(1_000L) }
                muxerThread = null
                muxerQueue = null
                runCatching { aFile.delete() }
                tempAudioFile = null
            }
        }

        startRootSupervisorLocked()
        return true
    }

    private fun startRootSegmentLocked(useSize: Boolean): Boolean {
        val segPath = "$ROOT_TMP_DIR/lumina_sr_${rootSessionId}_seg_${rootSegmentIndex}.mp4"
        rootCurrentRemotePath = segPath
        val sizeArg = if (useSize) "--size ${rootTargetWidth}x${rootTargetHeight} " else ""
        val cmd = "rm -f '$segPath' '$rootRemotePidFile'; " +
            "/system/bin/screenrecord --bit-rate $rootBitrateBps ${sizeArg}--time-limit $ROOT_SEGMENT_LIMIT_SEC '$segPath' & " +
            "SR_PID=\$!; echo \$SR_PID > '$rootRemotePidFile'; wait \$SR_PID"
        return try {
            val proc = ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            rootCurrentProcess = proc
            Thread({
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            Log.w(TAG, "[screenrecord] $line")
                        }
                    }
                }
            }, "Lumina-SrLog").apply {
                isDaemon = true
                start()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to spawn root screenrecord", e)
            rootCurrentProcess = null
            false
        }
    }

    private fun isRootSegmentHealthyLocked(): Boolean {
        val proc = rootCurrentProcess ?: return false
        if (!proc.isAlive) {
            val code = runCatching { proc.exitValue() }.getOrDefault(-1)
            Log.w(TAG, "screenrecord exited early code=$code path=$rootCurrentRemotePath")
            return false
        }
        return true
    }

    private fun startRootSupervisorLocked() {
        val proc = rootCurrentProcess ?: return
        val remotePath = rootCurrentRemotePath
        val segIdx = rootSegmentIndex
        rootSupervisorThread = Thread({
            val exitCode = runCatching { proc.waitFor() }.getOrDefault(-1)
            Log.i(TAG, "Root segment $segIdx exited code=$exitCode path=$remotePath")
            if (recordingActive && !paused && !stopRequested.get() && !stopping.get()) {
                synchronized(rootLock) {
                    if (rootCurrentProcess === proc && recordingActive && !paused && !stopRequested.get() && !stopping.get()) {
                        rootCurrentProcess = null
                        pullRootSegmentLocked(remotePath, segIdx)
                        rootSegmentIndex++
                        if (startRootSegmentLocked(rootUseSizeFlag)) {
                            startRootSupervisorLocked()
                        } else {
                            Log.e(TAG, "Failed to continue next root screenrecord segment")
                        }
                    }
                }
            }
        }, "Lumina-SrSupervisor").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopCurrentRootSegmentLocked(pullSegment: Boolean) {
        val proc = rootCurrentProcess
        val remotePath = rootCurrentRemotePath
        val segIdx = rootSegmentIndex
        val pidFile = rootRemotePidFile
        rootCurrentProcess = null
        if (proc != null) {
            runCatching {
                val killCmd = "PID=\$(cat '$pidFile' 2>/dev/null); " +
                    "if [ -n \"\$PID\" ]; then " +
                    "kill -INT \"\$PID\" 2>/dev/null; " +
                    "i=0; while kill -0 \"\$PID\" 2>/dev/null && [ \$i -lt 50 ]; do sleep 0.1; i=\$((i+1)); done; " +
                    "if kill -0 \"\$PID\" 2>/dev/null; then kill -TERM \"\$PID\" 2>/dev/null; sleep 0.5; fi; " +
                    "if kill -0 \"\$PID\" 2>/dev/null; then kill -KILL \"\$PID\" 2>/dev/null; fi; " +
                    "fi"
                ProcessBuilder("su", "-c", killCmd)
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(7, TimeUnit.SECONDS)
            }
            if (!proc.waitFor(2, TimeUnit.SECONDS)) {
                runCatching { proc.destroyForcibly() }
            }
        }
        if (pullSegment && remotePath.isNotEmpty()) {
            pullRootSegmentLocked(remotePath, segIdx)
        }
    }

    private fun pullRootSegmentLocked(remotePath: String, segIdx: Int) {
        if (remotePath.isEmpty()) return
        if (rootCurrentRemotePath == remotePath) {
            rootCurrentRemotePath = ""
        }
        val localFile = File(cacheDir, "lumina_sr_${rootSessionId}_seg_${segIdx}.mp4")
        if (localFile.exists()) localFile.delete()
        val appUid = Process.myUid()
        val moveCmd = "if [ -s '$remotePath' ]; then " +
            "mv -f '$remotePath' '${localFile.absolutePath}' && " +
            "chown $appUid:$appUid '${localFile.absolutePath}' && " +
            "chmod 600 '${localFile.absolutePath}' && " +
            "restorecon '${localFile.absolutePath}' 2>/dev/null || true; " +
            "fi"
        runCatching {
            val p = ProcessBuilder("su", "-c", moveCmd).redirectErrorStream(true).start()
            if (!p.waitFor(10, TimeUnit.SECONDS)) p.destroyForcibly()
        }
        if (localFile.exists() && localFile.length() > 1024L) {
            rootLocalSegments.add(localFile)
            Log.i(TAG, "Pulled root segment $segIdx bytes=${localFile.length()}")
        } else {
            Log.w(TAG, "Root segment $segIdx missing or empty at $remotePath")
            runCatching { localFile.delete() }
        }
    }

    private fun cleanupRootArtifacts() {
        val sid = rootSessionId
        if (sid.isNotEmpty()) {
            runCatching {
                ProcessBuilder("su", "-c", "rm -f $ROOT_TMP_DIR/lumina_sr_${sid}*")
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(3, TimeUnit.SECONDS)
            }
        }
        rootLocalSegments.forEach { runCatching { it.delete() } }
        rootLocalSegments.clear()
        runCatching { tempAudioFile?.delete() }
        tempAudioFile = null
        rootAudioMuxStarted = false
        rootSessionId = ""
    }

    private fun startAudioFileMuxer(
        queue: LinkedBlockingQueue<MuxEvent>,
        outputFile: File
    ) {
        muxerThread = Thread({
            val activeMuxer = try {
                MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            } catch (e: Exception) {
                Log.e(TAG, "Audio MediaMuxer init failed", e)
                return@Thread
            }
            var audioTrack = -1
            var started = false
            var audioFramesWritten = 0L
            val info = MediaCodec.BufferInfo()
            var writeBuf = ByteBuffer.allocateDirect(128 * 1024)

            try {
                while (true) {
                    val event = queue.poll(100L, TimeUnit.MILLISECONDS) ?: continue
                    when (event) {
                        is MuxEvent.AudioFormat -> {
                            if (audioTrack < 0 && !started) {
                                audioTrack = activeMuxer.addTrack(event.format)
                                activeMuxer.start()
                                started = true
                                rootAudioMuxStarted = true
                            }
                        }
                        is MuxEvent.AudioSample -> {
                            if (started && audioTrack >= 0) {
                                val pts = (audioFramesWritten * AAC_SAMPLES_PER_FRAME * 1_000_000L) /
                                    GameDeckAudioCapture.SAMPLE_RATE.toLong()
                                audioFramesWritten++
                                if (writeBuf.capacity() < event.data.size) {
                                    writeBuf = ByteBuffer.allocateDirect(event.data.size)
                                }
                                writeBuf.clear()
                                writeBuf.put(event.data)
                                writeBuf.flip()
                                info.set(0, event.data.size, pts, 0)
                                runCatching {
                                    activeMuxer.writeSampleData(audioTrack, writeBuf, info)
                                    audioSamplesWritten++
                                }.onFailure { err ->
                                    Log.w(TAG, "Audio file mux write failed: ${err.message}")
                                }
                            }
                        }
                        MuxEvent.Finish -> break
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Audio file muxer error", e)
            } finally {
                if (started) {
                    runCatching { activeMuxer.stop() }
                        .onFailure { Log.w(TAG, "Audio MediaMuxer.stop() warning: ${it.message}") }
                }
                runCatching { activeMuxer.release() }
                Log.i(TAG, "Audio temp file closed started=$started audioFrames=$audioSamplesWritten bytes=${outputFile.length()}")
            }
        }, "Lumina-AudioMux").apply {
            start()
        }
    }

    private fun remuxRootSegmentsAndAudio(
        segments: List<File>,
        audioFile: File?,
        outFile: File
    ): Boolean {
        val validSegments = segments.filter { it.exists() && it.length() > 1024L }
        if (validSegments.isEmpty()) return false
        val hasAudio = audioFile != null && audioFile.exists() && audioFile.length() > 512L && rootAudioMuxStarted

        // Single video-only segment needs no remux.
        if (validSegments.size == 1 && !hasAudio) {
            return runCatching {
                validSegments[0].inputStream().use { input ->
                    outFile.outputStream().use { out -> input.copyTo(out) }
                }
                outFile.exists() && outFile.length() > 1024L
            }.getOrDefault(false)
        }

        val firstExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var audioExtractor: MediaExtractor? = null
        return try {
            firstExtractor.setDataSource(validSegments[0].absolutePath)
            var videoFormat: MediaFormat? = null
            var rotation = 0
            for (i in 0 until firstExtractor.trackCount) {
                val fmt = firstExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    videoFormat = fmt
                    if (fmt.containsKey(MediaFormat.KEY_ROTATION)) {
                        rotation = runCatching { fmt.getInteger(MediaFormat.KEY_ROTATION) }.getOrDefault(0)
                    }
                    break
                }
            }
            firstExtractor.release()
            if (videoFormat == null) return false

            var audioFormat: MediaFormat? = null
            var audioSrcTrack = -1
            if (hasAudio && audioFile != null) {
                val ae = MediaExtractor().apply { setDataSource(audioFile.absolutePath) }
                audioExtractor = ae
                for (i in 0 until ae.trackCount) {
                    val fmt = ae.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioFormat = fmt
                        audioSrcTrack = i
                        break
                    }
                }
            }

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (rotation != 0) {
                runCatching { muxer.setOrientationHint(rotation) }
            }
            val outVideoTrack = muxer.addTrack(videoFormat)
            val outAudioTrack = if (audioFormat != null) muxer.addTrack(audioFormat) else -1
            muxer.start()

            val info = MediaCodec.BufferInfo()
            var buf = ByteBuffer.allocateDirect(2 * 1024 * 1024)
            var lastVideoPtsUs = -1L
            var totalVideoFrames = 0L

            for (segFile in validSegments) {
                val segExtractor = MediaExtractor()
                try {
                    segExtractor.setDataSource(segFile.absolutePath)
                    var segVideoTrack = -1
                    for (i in 0 until segExtractor.trackCount) {
                        val mime = segExtractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
                        if (mime.startsWith("video/")) {
                            segVideoTrack = i
                            break
                        }
                    }
                    if (segVideoTrack < 0) continue
                    segExtractor.selectTrack(segVideoTrack)
                    var segBasePtsUs: Long? = null
                    val offsetUs = if (lastVideoPtsUs >= 0L) lastVideoPtsUs + 16_667L else 0L

                    while (true) {
                        val sampleSize = segExtractor.readSampleData(buf, 0)
                        if (sampleSize < 0) break
                        if (sampleSize > buf.capacity()) {
                            buf = ByteBuffer.allocateDirect(sampleSize)
                            continue
                        }
                        val rawPts = segExtractor.sampleTime
                        val base = segBasePtsUs ?: rawPts.also { segBasePtsUs = it }
                        var pts = (rawPts - base + offsetUs).coerceAtLeast(0L)
                        if (pts <= lastVideoPtsUs) {
                            pts = lastVideoPtsUs + MIN_PTS_STEP_US
                        }
                        lastVideoPtsUs = pts
                        val flags = if ((segExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        info.set(0, sampleSize, pts, flags)
                        buf.position(0)
                        buf.limit(sampleSize)
                        muxer.writeSampleData(outVideoTrack, buf, info)
                        totalVideoFrames++
                        segExtractor.advance()
                    }
                } finally {
                    runCatching { segExtractor.release() }
                }
            }

            var totalAudioFrames = 0L
            if (outAudioTrack >= 0 && audioExtractor != null && audioSrcTrack >= 0) {
                audioExtractor.selectTrack(audioSrcTrack)
                var lastAudioPtsUs = -1L
                while (true) {
                    val sampleSize = audioExtractor.readSampleData(buf, 0)
                    if (sampleSize < 0) break
                    var pts = audioExtractor.sampleTime.coerceAtLeast(0L)
                    if (pts <= lastAudioPtsUs) {
                        pts = lastAudioPtsUs + MIN_PTS_STEP_US
                    }
                    lastAudioPtsUs = pts
                    info.set(0, sampleSize, pts, 0)
                    buf.position(0)
                    buf.limit(sampleSize)
                    muxer.writeSampleData(outAudioTrack, buf, info)
                    totalAudioFrames++
                    audioExtractor.advance()
                }
            }

            muxer.stop()
            muxer.release()
            muxer = null
            Log.i(
                TAG,
                "Remuxed root segments=${validSegments.size} videoFrames=$totalVideoFrames audioFrames=$totalAudioFrames rot=$rotation bytes=${outFile.length()}"
            )
            totalVideoFrames > 0L && outFile.exists() && outFile.length() > 1024L
        } catch (e: Exception) {
            Log.e(TAG, "Root remux failed", e)
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            // Fallback to first video-only segment if muxing audio failed.
            if (validSegments.isNotEmpty()) {
                runCatching {
                    validSegments[0].inputStream().use { input ->
                        outFile.outputStream().use { out -> input.copyTo(out) }
                    }
                }
                outFile.exists() && outFile.length() > 1024L
            } else {
                false
            }
        } finally {
            runCatching { firstExtractor.release() }
            runCatching { audioExtractor?.release() }
        }
    }

    private data class PreparedEncoder(
        val codec: MediaCodec,
        val surface: Surface,
        val fps: Int
    )

    private fun prepareVideoEncoder(
        width: Int,
        height: Int,
        preferredFps: Int,
        bitrateBps: Int
    ): PreparedEncoder {
        val fpsCandidates = buildList {
            add(preferredFps)
            if (preferredFps > 90) add(90)
            if (preferredFps > 60) add(60)
            if (preferredFps > 30) add(30)
        }
        var lastError: Exception? = null
        for (fps in fpsCandidates) {
            val profiles = listOf(
                buildVideoFormat(width, height, fps, bitrateBps, tuned = true),
                buildVideoFormat(width, height, fps, bitrateBps, tuned = false)
            )
            for (format in profiles) {
                var codec: MediaCodec? = null
                var surface: Surface? = null
                try {
                    codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    surface = codec.createInputSurface()
                    val name = runCatching { codec.name }.getOrDefault("unknown")
                    if (name.startsWith("c2.android.") || name.startsWith("OMX.google.") || name.contains(".sw.", ignoreCase = true)) {
                        Log.w(TAG, "Using software AVC encoder: $name")
                    }
                    return PreparedEncoder(codec, surface, fps)
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "AVC encoder configure failed at ${width}x${height}@${fps}fps: ${e.message}")
                    runCatching { surface?.release() }
                    runCatching { codec?.release() }
                }
            }
        }
        throw lastError ?: IllegalStateException("AVC encoder init failed")
    }

    private fun buildVideoFormat(
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        tuned: Boolean
    ): MediaFormat {
        val framePeriodUs = (1_000_000L / fps.coerceAtLeast(15)).coerceAtLeast(8_333L)
        return MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps.coerceAtLeast(1_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, framePeriodUs)
            if (tuned) {
                setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
                setInteger(MediaFormat.KEY_PRIORITY, 1)
                setFloat("max-fps-to-encoder", fps.toFloat())
            }
        }
    }

    private fun startVideoDrainThread(
        codec: MediaCodec,
        queue: LinkedBlockingQueue<MuxEvent>,
        fps: Int
    ) {
        val framePeriodUs = (1_000_000L / fps.coerceAtLeast(15)).coerceAtLeast(8_333L)
        videoDrainThread = Thread({
            val info = MediaCodec.BufferInfo()
            var eosSignaled = false
            var eosDeadlineMs = 0L
            var basePtsUs: Long? = null
            var pausedOffsetUs = 0L
            var lastVideoPtsUs = -1L

            try {
                while (true) {
                    if (stopRequested.get() && !eosSignaled) {
                        eosSignaled = true
                        eosDeadlineMs = SystemClock.elapsedRealtime() + VIDEO_EOS_TIMEOUT_MS
                        runCatching { codec.signalEndOfInputStream() }
                            .onFailure { Log.w(TAG, "signalEndOfInputStream warning: ${it.message}") }
                    }
                    if (eosSignaled && SystemClock.elapsedRealtime() >= eosDeadlineMs) {
                        Log.w(TAG, "Video encoder EOS timeout reached; finalizing stream")
                        break
                    }

                    val outIndex = try {
                        codec.dequeueOutputBuffer(info, 50_000L)
                    } catch (e: Exception) {
                        Log.w(TAG, "Video dequeueOutputBuffer ended: ${e.message}")
                        break
                    }

                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            queue.offer(MuxEvent.CheckStart)
                            if (eosSignaled && basePtsUs == null) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            queue.offer(MuxEvent.VideoFormat(codec.outputFormat))
                        }
                        outIndex >= 0 -> {
                            val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            val isKeyFrame = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

                            if (!isConfig && info.size > 0 && !paused) {
                                val rawPts = info.presentationTimeUs
                                val shouldEmit = if (awaitingResumeKeyFrame) {
                                    if (isKeyFrame) {
                                        awaitingResumeKeyFrame = false
                                        val base = basePtsUs
                                        if (base != null && lastVideoPtsUs >= 0L) {
                                            pausedOffsetUs = (rawPts - base) - (lastVideoPtsUs + framePeriodUs)
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                } else {
                                    true
                                }

                                if (shouldEmit) {
                                    val buffer = codec.getOutputBuffer(outIndex)
                                    if (buffer != null) {
                                        buffer.position(info.offset)
                                        buffer.limit(info.offset + info.size)
                                        val packet = ByteArray(info.size)
                                        buffer.get(packet)

                                        val base = basePtsUs ?: rawPts.also { basePtsUs = it }
                                        var relPts = (rawPts - base - pausedOffsetUs).coerceAtLeast(0L)
                                        if (relPts <= lastVideoPtsUs) {
                                            relPts = lastVideoPtsUs + MIN_PTS_STEP_US
                                        }
                                        lastVideoPtsUs = relPts
                                        queue.offer(
                                            MuxEvent.VideoSample(packet, relPts, isKeyFrame),
                                            200L,
                                            TimeUnit.MILLISECONDS
                                        )
                                    }
                                }
                            }

                            runCatching { codec.releaseOutputBuffer(outIndex, false) }
                            if (isEos) break
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Video drain loop crashed", e)
            }
        }, "Lumina-VideoDrain").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
    }

    private fun startMuxerWriter(
        queue: LinkedBlockingQueue<MuxEvent>,
        outputFile: File,
        initialExpectAudio: Boolean
    ) {
        muxerThread = Thread({
            val activeMuxer = try {
                MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            } catch (e: Exception) {
                Log.e(TAG, "MediaMuxer init failed", e)
                muxWriteFailed.set(true)
                stopRequested.set(true)
                return@Thread
            }
            var videoTrack = -1
            var audioTrack = -1
            var expectAudio = initialExpectAudio
            var started = false
            var videoFormatAtMs = 0L
            var videoAnchored = false
            var lastVideoPts = -1L
            var audioFramesWritten = 0L
            val pendingVideo = ArrayDeque<MuxEvent.VideoSample>(MAX_PENDING_VIDEO_SAMPLES)
            val info = MediaCodec.BufferInfo()
            val bufCapacity = 1024 * 1024
            var writeBuf = ByteBuffer.allocateDirect(bufCapacity)

            fun ensureBuffer(size: Int): ByteBuffer {
                if (writeBuf.capacity() < size) {
                    writeBuf = ByteBuffer.allocateDirect(size)
                }
                writeBuf.clear()
                return writeBuf
            }

            fun writeVideoSample(sample: MuxEvent.VideoSample) {
                if (!started || videoTrack < 0 || muxWriteFailed.get()) return
                if (!videoAnchored && !sample.isKeyFrame) return
                val pts = if (sample.ptsUs <= lastVideoPts) lastVideoPts + MIN_PTS_STEP_US else sample.ptsUs
                lastVideoPts = pts
                videoAnchored = true
                val target = ensureBuffer(sample.data.size)
                target.put(sample.data)
                target.flip()
                info.set(
                    0,
                    sample.data.size,
                    pts,
                    if (sample.isKeyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                )
                runCatching {
                    activeMuxer.writeSampleData(videoTrack, target, info)
                    videoSamplesWritten++
                }.onFailure { err ->
                    if (!muxWriteFailed.getAndSet(true)) {
                        Log.e(TAG, "MediaMuxer write video failed", err)
                        stopRequested.set(true)
                    }
                }
            }

            fun tryStart() {
                if (started || videoTrack < 0) return
                val audioReady = !expectAudio ||
                    audioTrack >= 0 ||
                    (videoFormatAtMs > 0L && SystemClock.elapsedRealtime() - videoFormatAtMs >= AUDIO_FORMAT_TIMEOUT_MS)
                if (!audioReady) return
                if (expectAudio && audioTrack < 0) {
                    Log.w(TAG, "Audio format timeout; continuing video-only")
                    expectAudio = false
                }
                runCatching {
                    activeMuxer.start()
                    started = true
                    muxStartedWithVideo = true
                }.onFailure { err ->
                    Log.e(TAG, "MediaMuxer.start() failed", err)
                    muxWriteFailed.set(true)
                    stopRequested.set(true)
                    return
                }
                while (pendingVideo.isNotEmpty()) {
                    writeVideoSample(pendingVideo.removeFirst())
                }
            }

            try {
                while (true) {
                    val event = queue.poll(100L, TimeUnit.MILLISECONDS)
                    if (event == null) {
                        tryStart()
                        continue
                    }
                    when (event) {
                        is MuxEvent.VideoFormat -> {
                            if (videoTrack < 0 && !started) {
                                videoTrack = activeMuxer.addTrack(event.format)
                                videoFormatAtMs = SystemClock.elapsedRealtime()
                                tryStart()
                            }
                        }
                        is MuxEvent.AudioFormat -> {
                            if (audioTrack < 0 && !started) {
                                audioTrack = activeMuxer.addTrack(event.format)
                                tryStart()
                            }
                        }
                        MuxEvent.AudioUnavailable -> {
                            expectAudio = false
                            tryStart()
                        }
                        MuxEvent.CheckStart -> {
                            tryStart()
                        }
                        is MuxEvent.VideoSample -> {
                            tryStart()
                            if (started) {
                                writeVideoSample(event)
                            } else {
                                if (pendingVideo.size >= MAX_PENDING_VIDEO_SAMPLES) {
                                    pendingVideo.removeFirst()
                                }
                                pendingVideo.addLast(event)
                            }
                        }
                        is MuxEvent.AudioSample -> {
                            if (started && audioTrack >= 0 && videoAnchored && !muxWriteFailed.get()) {
                                val pts = (audioFramesWritten * AAC_SAMPLES_PER_FRAME * 1_000_000L) /
                                    GameDeckAudioCapture.SAMPLE_RATE.toLong()
                                audioFramesWritten++
                                val target = ensureBuffer(event.data.size)
                                target.put(event.data)
                                target.flip()
                                info.set(0, event.data.size, pts, 0)
                                runCatching {
                                    activeMuxer.writeSampleData(audioTrack, target, info)
                                    audioSamplesWritten++
                                }.onFailure { err ->
                                    if (!muxWriteFailed.getAndSet(true)) {
                                        Log.e(TAG, "MediaMuxer write audio failed", err)
                                        stopRequested.set(true)
                                    }
                                }
                            }
                        }
                        MuxEvent.Finish -> break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Muxer writer error", e)
                muxWriteFailed.set(true)
            } finally {
                pendingVideo.clear()
                if (started) {
                    runCatching { activeMuxer.stop() }
                        .onFailure { Log.w(TAG, "MediaMuxer.stop() warning: ${it.message}") }
                }
                runCatching { activeMuxer.release() }
                Log.i(
                    TAG,
                    "Muxer closed started=$started videoFrames=$videoSamplesWritten audioFrames=$audioSamplesWritten failed=${muxWriteFailed.get()}"
                )
            }
        }, "Lumina-MuxWriter").apply {
            start()
        }
    }

    private fun handleTogglePause() {
        if (!recordingActive || stopping.get()) return
        val now = SystemClock.elapsedRealtime()
        if (!paused) {
            paused = true
            audioCapture?.setPaused(true)
            accumulatedMs += (now - segmentStartMs).coerceAtLeast(0L)
            if (activeBackend == RecordBackend.ROOT_ENGINE) {
                serviceScope.launch {
                    rootEngineClient.setPaused(true)
                }
            } else if (activeBackend == RecordBackend.ROOT_SCREENRECORD) {
                serviceScope.launch {
                    synchronized(rootLock) {
                        if (activeBackend == RecordBackend.ROOT_SCREENRECORD) {
                            stopCurrentRootSegmentLocked(pullSegment = true)
                        }
                    }
                }
            }
            _sessionState.update {
                it.copy(
                    isPaused = true,
                    elapsedSec = (accumulatedMs / 1000L).toInt().coerceAtLeast(0)
                )
            }
            updateNotification(
                deckText(
                    this,
                    "Rekaman dijeda · ${formatRecordDuration((accumulatedMs / 1000L).toInt())}",
                    "Recording paused · ${formatRecordDuration((accumulatedMs / 1000L).toInt())}"
                )
            )
        } else {
            if (activeBackend == RecordBackend.ROOT_ENGINE) {
                serviceScope.launch {
                    val resumed = rootEngineClient.setPaused(false)
                    if (resumed) {
                        segmentStartMs = SystemClock.elapsedRealtime()
                        paused = false
                        _sessionState.update { it.copy(isPaused = false) }
                        updateNotification(
                            deckText(
                                this@GameDeckRecordService,
                                "Merekam $activeQualityLabel · $activeFps FPS",
                                "Recording $activeQualityLabel · $activeFps FPS"
                            )
                        )
                    } else if (recordingActive && !stopping.get()) {
                        emitNotice(
                            deckText(this@GameDeckRecordService, "Gagal melanjutkan rekaman", "Failed to resume recording"),
                            "error"
                        )
                        stopAndSaveRecording()
                    }
                }
            } else if (activeBackend == RecordBackend.ROOT_SCREENRECORD) {
                serviceScope.launch {
                    var resumed = false
                    synchronized(rootLock) {
                        if (activeBackend == RecordBackend.ROOT_SCREENRECORD && recordingActive && !stopRequested.get() && !stopping.get()) {
                            rootSegmentIndex++
                            resumed = startRootSegmentLocked(rootUseSizeFlag)
                            if (resumed) {
                                startRootSupervisorLocked()
                            } else {
                                Log.e(TAG, "Failed to resume root screenrecord segment")
                            }
                        }
                    }
                    if (resumed) {
                        audioCapture?.setPaused(false)
                        segmentStartMs = SystemClock.elapsedRealtime()
                        paused = false
                        _sessionState.update { it.copy(isPaused = false) }
                        updateNotification(
                            deckText(
                                this@GameDeckRecordService,
                                "Merekam $activeQualityLabel",
                                "Recording $activeQualityLabel"
                            )
                        )
                    } else if (recordingActive && !stopping.get()) {
                        emitNotice(
                            deckText(this@GameDeckRecordService, "Gagal melanjutkan rekaman", "Failed to resume recording"),
                            "error"
                        )
                        stopAndSaveRecording()
                    }
                }
            } else {
                awaitingResumeKeyFrame = true
                videoCodec?.let { codec ->
                    runCatching {
                        val sync = Bundle().apply {
                            putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
                        }
                        codec.setParameters(sync)
                    }
                }
                audioCapture?.setPaused(false)
                segmentStartMs = now
                paused = false
                _sessionState.update { it.copy(isPaused = false) }
                updateNotification(deckText(this, "Merekam $activeQualityLabel · $activeFps FPS", "Recording $activeQualityLabel · $activeFps FPS"))
            }
        }
    }

    private fun handleStop() {
        if (recordingActive) {
            stopAndSaveRecording()
        } else if (!_sessionState.value.isSaving) {
            cleanupAndStop()
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && recordingActive) {
                if (!paused) {
                    val activeMs = (SystemClock.elapsedRealtime() - segmentStartMs).coerceAtLeast(0L)
                    val sec = ((accumulatedMs + activeMs) / 1000L).toInt().coerceAtLeast(0)
                    if (_sessionState.value.elapsedSec != sec) {
                        _sessionState.update { it.copy(elapsedSec = sec) }
                    }
                }
                delay(400L)
            }
        }
    }

    private fun stopAndSaveRecording() {
        if (!stopping.compareAndSet(false, true)) return
        val wasPaused = paused
        val backend = activeBackend
        val totalActiveMs = if (wasPaused) {
            accumulatedMs
        } else {
            accumulatedMs + (SystemClock.elapsedRealtime() - segmentStartMs).coerceAtLeast(0L)
        }
        recordingActive = false
        paused = false
        timerJob?.cancel()
        timerJob = null

        _sessionState.update {
            it.copy(
                isRecording = false,
                isPaused = false,
                isSaving = true,
                elapsedSec = 0
            )
        }
        updateNotification(deckText(this, "Menyimpan rekaman...", "Saving recording..."))

        serviceScope.launch {
            if (!wasPaused && totalActiveMs < 750L) {
                delay(750L - totalActiveMs)
            }

            stopRequested.set(true)

            val outFile = tempOutputFile
            var saved = false
            try {
                if (backend == RecordBackend.ROOT_ENGINE) {
                    val stopRes = rootEngineClient.stopSession()
                    val remoteOut = rootEngineOutputPath
                    rootEngineOutputPath = ""
                    runCatching { rootEngineClient.shutdown() }
                    Log.i(
                        TAG,
                        "ROOT_ENGINE stopped ok=${stopRes.ok} videoFrames=${stopRes.videoFrames} audioFrames=${stopRes.audioFrames} bytes=${stopRes.bytes} rot=${stopRes.rotation} err=${stopRes.error}"
                    )
                    if (stopRes.ok && outFile != null && remoteOut.isNotEmpty()) {
                        val appUid = Process.myUid()
                        val moveCmd = "if [ -s '$remoteOut' ]; then " +
                            "mv -f '$remoteOut' '${outFile.absolutePath}' && " +
                            "chown $appUid:$appUid '${outFile.absolutePath}' && " +
                            "chmod 600 '${outFile.absolutePath}' && " +
                            "restorecon '${outFile.absolutePath}' 2>/dev/null || true; " +
                            "fi"
                        runCatching {
                            val p = ProcessBuilder("su", "-c", moveCmd).redirectErrorStream(true).start()
                            if (!p.waitFor(10, TimeUnit.SECONDS)) p.destroyForcibly()
                        }
                        if (outFile.exists() && outFile.length() > 1024L) {
                            saved = saveToMovies(outFile)
                            Log.i(TAG, "ROOT_ENGINE recording saved=$saved bytes=${outFile.length()}")
                        } else {
                            Log.w(TAG, "ROOT_ENGINE output missing after move: $remoteOut")
                        }
                    } else if (remoteOut.isNotEmpty()) {
                        runCatching {
                            ProcessBuilder("su", "-c", "rm -f '$remoteOut'")
                                .redirectErrorStream(true)
                                .start()
                                .waitFor(3, TimeUnit.SECONDS)
                        }
                    }
                } else if (backend == RecordBackend.ROOT_SCREENRECORD) {
                    runCatching { audioCapture?.stop() }
                    audioCapture = null

                    muxerQueue?.let { q -> runCatching { q.put(MuxEvent.Finish) } }
                    runCatching { muxerThread?.join(3_000L) }
                    muxerThread = null
                    muxerQueue = null

                    synchronized(rootLock) {
                        stopCurrentRootSegmentLocked(pullSegment = true)
                    }
                    runCatching { rootSupervisorThread?.join(2_000L) }
                    rootSupervisorThread = null

                    projectionCallback?.let { cb ->
                        runCatching { mediaProjection?.unregisterCallback(cb) }
                    }
                    projectionCallback = null
                    runCatching { mediaProjection?.stop() }
                    mediaProjection = null

                    val segmentsSnapshot = rootLocalSegments.toList()
                    val audioFile = tempAudioFile
                    if (outFile != null && segmentsSnapshot.isNotEmpty()) {
                        val remuxOk = remuxRootSegmentsAndAudio(segmentsSnapshot, audioFile, outFile)
                        if (remuxOk && outFile.exists() && outFile.length() > 1024L) {
                            saved = saveToMovies(outFile)
                            Log.i(TAG, "Root recording saved=$saved segments=${segmentsSnapshot.size} bytes=${outFile.length()}")
                        } else {
                            Log.w(TAG, "Root remux produced invalid file segments=${segmentsSnapshot.size} bytes=${outFile.length()}")
                        }
                    } else {
                        Log.w(TAG, "Root recording had no valid segments (count=${segmentsSnapshot.size})")
                    }
                } else {
                    runCatching { virtualDisplay?.release() }
                    virtualDisplay = null

                    runCatching { audioCapture?.stop() }
                    audioCapture = null

                    runCatching { videoDrainThread?.join(VIDEO_EOS_TIMEOUT_MS + 1_500L) }
                    videoDrainThread = null

                    muxerQueue?.let { q ->
                        runCatching { q.put(MuxEvent.Finish) }
                    }
                    runCatching { muxerThread?.join(3_000L) }
                    muxerThread = null
                    muxerQueue = null

                    runCatching { videoCodec?.stop() }
                    runCatching { videoCodec?.release() }
                    videoCodec = null

                    runCatching { inputSurface?.release() }
                    inputSurface = null

                    projectionCallback?.let { cb ->
                        runCatching { mediaProjection?.unregisterCallback(cb) }
                    }
                    projectionCallback = null
                    runCatching { mediaProjection?.stop() }
                    mediaProjection = null

                    if (
                        muxStartedWithVideo &&
                        !muxWriteFailed.get() &&
                        outFile != null &&
                        outFile.exists() &&
                        outFile.length() > 1024L
                    ) {
                        saved = saveToMovies(outFile)
                        Log.i(TAG, "MediaCodec recording saved=$saved bytes=${outFile.length()}")
                    } else {
                        Log.w(
                            TAG,
                            "Skipping save: started=$muxStartedWithVideo failed=${muxWriteFailed.get()} bytes=${outFile?.length() ?: 0L}"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error finalizing recording backend=$backend", e)
            } finally {
                cleanupTempFiles()
                _sessionState.update { it.copy(isSaving = false) }
                if (saved) {
                    emitNotice(deckText(this@GameDeckRecordService, "Rekaman tersimpan di Movies/LuminaTweaks", "Recording saved to Movies/LuminaTweaks"), "check_circle")
                } else {
                    emitNotice(deckText(this@GameDeckRecordService, "Rekaman gagal disimpan", "Failed to save recording"), "error")
                }
                withContext(Dispatchers.Main) {
                    if (!destroyed) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        serviceScope.cancel()
                    }
                }
            }
        }
    }

    private fun saveToMovies(sourceFile: File): Boolean {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filename = "REC_$stamp.mp4"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, filename)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000L)
                put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LuminaTweaks")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            return try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return false
                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                true
            } catch (e: Exception) {
                Log.e(TAG, "MediaStore save failed", e)
                runCatching { resolver.delete(uri, null, null) }
                false
            }
        }

        val outDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            "LuminaTweaks"
        )
        if (!outDir.exists()) outDir.mkdirs()
        val dest = File(outDir, filename)
        return try {
            sourceFile.inputStream().use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            }
            runCatching {
                MediaScannerConnection.scanFile(
                    this,
                    arrayOf(dest.absolutePath),
                    arrayOf("video/mp4"),
                    null
                )
            }
            dest.exists() && dest.length() > 1024L
        } catch (e: Exception) {
            Log.e(TAG, "Legacy file save failed", e)
            false
        }
    }

    private fun cleanupAndStop() {
        timerJob?.cancel()
        timerJob = null
        recordingActive = false
        paused = false
        stopRequested.set(true)
        val pendingRootOut = rootEngineOutputPath
        rootEngineOutputPath = ""
        if (pendingRootOut.isNotEmpty()) {
            serviceScope.launch {
                runCatching { rootEngineClient.stopSession() }
                runCatching { rootEngineClient.shutdown() }
                runCatching {
                    ProcessBuilder("su", "-c", "rm -f '$pendingRootOut'")
                        .redirectErrorStream(true)
                        .start()
                        .waitFor(3, TimeUnit.SECONDS)
                }
            }
        }
        synchronized(rootLock) {
            stopCurrentRootSegmentLocked(pullSegment = false)
        }
        runCatching { rootSupervisorThread?.join(1_000L) }
        rootSupervisorThread = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { audioCapture?.stop() }
        audioCapture = null
        runCatching { videoDrainThread?.join(1_500L) }
        videoDrainThread = null
        muxerQueue?.offer(MuxEvent.Finish)
        runCatching { muxerThread?.join(1_500L) }
        muxerThread = null
        muxerQueue = null
        runCatching { videoCodec?.stop() }
        runCatching { videoCodec?.release() }
        videoCodec = null
        runCatching { inputSurface?.release() }
        inputSurface = null
        projectionCallback?.let { cb ->
            runCatching { mediaProjection?.unregisterCallback(cb) }
        }
        projectionCallback = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        cleanupTempFiles()
        _sessionState.update {
            it.copy(isRecording = false, isPaused = false, isSaving = false, elapsedSec = 0)
        }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun cleanupTempFiles() {
        cleanupRootArtifacts()
        runCatching { tempOutputFile?.delete() }
        tempOutputFile = null
    }

    private fun buildNotification(contentText: String): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            deckText(this, "GameDeck Rekam Layar", "GameDeck Screen Record"),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pausePending = PendingIntent.getService(
            this,
            1,
            Intent(this, GameDeckRecordService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPending = PendingIntent.getService(
            this,
            2,
            Intent(this, GameDeckRecordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Lumina GameDeck")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (recordingActive) {
            builder.addAction(
                if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (paused) deckText(this, "Lanjut", "Resume") else deckText(this, "Jeda", "Pause"),
                pausePending
            )
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, deckText(this, "Berhenti", "Stop"), stopPending)
        }
        return builder.build()
    }

    private fun updateNotification(contentText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    override fun onDestroy() {
        destroyed = true
        timerJob?.cancel()
        if (recordingActive && !stopping.get()) {
            stopAndSaveRecording()
        } else if (!_sessionState.value.isSaving) {
            cleanupTempFiles()
            serviceScope.cancel()
        }
        super.onDestroy()
    }
}

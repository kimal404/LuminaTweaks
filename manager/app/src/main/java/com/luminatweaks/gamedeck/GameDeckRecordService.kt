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
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.MediaScannerConnection
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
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
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

        const val ACTION_START = "com.luminatweaks.gamedeck.RECORD_START"
        const val ACTION_TOGGLE_PAUSE = "com.luminatweaks.gamedeck.RECORD_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.luminatweaks.gamedeck.RECORD_STOP"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_QUALITY = "extra_quality"
        private const val EXTRA_FPS = "extra_fps"
        private const val EXTRA_BITRATE = "extra_bitrate"
        private const val EXTRA_AUDIO = "extra_audio"

        private val _sessionState = MutableStateFlow(GameDeckRecordSessionState())
        internal val sessionState: StateFlow<GameDeckRecordSessionState> = _sessionState.asStateFlow()

        internal fun startRecording(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            config: ScreenRecordConfig
        ) {
            val intent = Intent(context, GameDeckRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
                putExtra(EXTRA_QUALITY, config.quality.key)
                putExtra(EXTRA_FPS, config.fps)
                putExtra(EXTRA_BITRATE, config.bitrateMbps)
                putExtra(EXTRA_AUDIO, config.audioMode.key)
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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var audioCapture: GameDeckAudioCapture? = null

    private var tempVideoFile: File? = null
    private var tempAudioFile: File? = null
    private var tempFinalFile: File? = null

    private var timerJob: Job? = null
    private var accumulatedMs = 0L
    private var segmentStartMs = 0L
    private var activeQualityLabel = "1080p"
    private var activeFps = 60

    private val stopping = AtomicBoolean(false)

    @Volatile
    private var recordingActive = false

    @Volatile
    private var paused = false

    @Volatile
    private var destroyed = false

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
        if (recordingActive || _sessionState.value.isSaving) return

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultCode == 0 || resultData == null) {
            stopSelf()
            return
        }

        val quality = ScreenRecordQuality.fromKey(intent.getStringExtra(EXTRA_QUALITY))
        val requestedFps = intent.getIntExtra(EXTRA_FPS, 60).let { if (it in RECORD_FPS_OPTIONS) it else 60 }
        val bitrateMbps = intent.getIntExtra(EXTRA_BITRATE, 8).coerceIn(4, 16)
        val requestedAudio = ScreenRecordAudioMode.fromKey(intent.getStringExtra(EXTRA_AUDIO))
        val hasAudioPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val effectiveAudio = if (requestedAudio.needsRecordAudioPermission && !hasAudioPerm) {
            ScreenRecordAudioMode.OFF
        } else {
            requestedAudio
        }

        try {
            val notification = buildNotification(deckText(this, "Menyiapkan rekaman...", "Preparing recording..."))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                var fgType = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                if (effectiveAudio != ScreenRecordAudioMode.OFF && hasAudioPerm) {
                    fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
                startForeground(NOTIFICATION_ID, notification, fgType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mpManager.getMediaProjection(resultCode, resultData)
            if (projection == null) {
                emitNotice(deckText(this, "Gagal memulai izin rekam layar", "Failed to start screen record permission"), "error")
                cleanupAndStop()
                return
            }
            mediaProjection = projection

            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    if (recordingActive && !stopping.get()) {
                        stopAndSaveRecording()
                    }
                }
            }
            projectionCallback = callback
            projection.registerCallback(callback, null)

            val (targetWidth, targetHeight) = GameDeckCodecHelper.resolveTargetSize(this, quality.maxShortSide)
            val densityDpi = resources.displayMetrics.densityDpi
            val bitrateBps = bitrateMbps * 1_000_000
            val stamp = System.currentTimeMillis()
            val videoFile = File(cacheDir, "lumina_rec_v_$stamp.mp4")
            val audioFile = File(cacheDir, "lumina_rec_a_$stamp.mp4")
            val finalFile = File(cacheDir, "lumina_rec_f_$stamp.mp4")
            tempVideoFile = videoFile
            tempAudioFile = audioFile
            tempFinalFile = finalFile

            val (recorder, actualFps) = prepareRecorderWithFallback(
                width = targetWidth,
                height = targetHeight,
                preferredFps = requestedFps,
                bitrateBps = bitrateBps,
                outputFile = videoFile
            )
            mediaRecorder = recorder
            activeQualityLabel = quality.label
            activeFps = actualFps

            virtualDisplay = projection.createVirtualDisplay(
                "LuminaGameDeckRecord",
                targetWidth,
                targetHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )
            if (virtualDisplay == null) {
                throw IllegalStateException("VirtualDisplay gagal dibuat")
            }

            if (effectiveAudio != ScreenRecordAudioMode.OFF) {
                val capture = GameDeckAudioCapture(
                    mediaProjection = projection,
                    mode = effectiveAudio,
                    outputFile = audioFile
                )
                if (capture.start()) {
                    audioCapture = capture
                } else {
                    Log.w(TAG, "Audio capture unavailable; continuing video-only")
                }
            }

            recorder.start()
            accumulatedMs = 0L
            segmentStartMs = SystemClock.elapsedRealtime()
            paused = false
            stopping.set(false)
            recordingActive = true

            _sessionState.update {
                it.copy(
                    isRecording = true,
                    isPaused = false,
                    isSaving = false,
                    elapsedSec = 0
                )
            }
            if (actualFps < requestedFps) {
                emitNotice(deckText(this, "${requestedFps} FPS tidak didukung · Pakai ${actualFps} FPS", "${requestedFps} FPS unsupported · Using ${actualFps} FPS"), "info")
            }
            updateNotification(deckText(this, "Merekam $activeQualityLabel · $activeFps FPS", "Recording $activeQualityLabel · $activeFps FPS"))
            startTimerLoop()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start screen recording", e)
            emitNotice(deckText(this, "Gagal mulai rekam: ${(e.message ?: "error").take(38)}", "Failed to start recording: ${(e.message ?: "error").take(38)}"), "error")
            cleanupAndStop()
        }
    }

    private fun prepareRecorderWithFallback(
        width: Int,
        height: Int,
        preferredFps: Int,
        bitrateBps: Int,
        outputFile: File
    ): Pair<MediaRecorder, Int> {
        val candidates = buildList {
            add(preferredFps)
            if (preferredFps > 90) add(90)
            if (preferredFps > 60) add(60)
        }
        var lastError: Exception? = null
        for (fps in candidates) {
            try {
                return createPreparedRecorder(width, height, fps, bitrateBps, outputFile) to fps
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "MediaRecorder prepare failed at ${fps}fps", e)
                runCatching { outputFile.delete() }
            }
        }
        throw lastError ?: IllegalStateException("MediaRecorder prepare failed")
    }

    private fun createPreparedRecorder(
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        outputFile: File
    ): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            recorder.apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(outputFile.absolutePath)
                setVideoSize(width, height)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoEncodingBitRate(bitrateBps)
                setVideoFrameRate(fps)
                prepare()
            }
            return recorder
        } catch (e: Exception) {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
            throw e
        }
    }

    private fun handleTogglePause() {
        if (!recordingActive || stopping.get()) return
        val recorder = mediaRecorder ?: return
        val now = SystemClock.elapsedRealtime()
        if (!paused) {
            runCatching {
                recorder.pause()
                audioCapture?.setPaused(true)
                accumulatedMs += (now - segmentStartMs).coerceAtLeast(0L)
                paused = true
                _sessionState.update {
                    it.copy(
                        isPaused = true,
                        elapsedSec = (accumulatedMs / 1000L).toInt().coerceAtLeast(0)
                    )
                }
                updateNotification(deckText(this, "Rekaman dijeda · ${formatRecordDuration((accumulatedMs / 1000L).toInt())}", "Recording paused · ${formatRecordDuration((accumulatedMs / 1000L).toInt())}"))
            }.onFailure { e ->
                Log.w(TAG, "MediaRecorder.pause() failed", e)
                emitNotice(deckText(this, "Jeda tidak didukung perangkat ini", "Pause not supported on this device"), "error")
            }
        } else {
            runCatching {
                recorder.resume()
                audioCapture?.setPaused(false)
                segmentStartMs = now
                paused = false
                _sessionState.update { it.copy(isPaused = false) }
                updateNotification(deckText(this, "Merekam $activeQualityLabel · $activeFps FPS", "Recording $activeQualityLabel · $activeFps FPS"))
            }.onFailure { e ->
                Log.w(TAG, "MediaRecorder.resume() failed", e)
                emitNotice(deckText(this, "Gagal melanjutkan rekaman", "Failed to resume recording"), "error")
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

            runCatching { mediaRecorder?.stop() }
                .onFailure { Log.w(TAG, "MediaRecorder.stop() warning: ${it.message}") }
            runCatching { mediaRecorder?.reset() }
            runCatching { mediaRecorder?.release() }
            mediaRecorder = null

            runCatching { virtualDisplay?.release() }
            virtualDisplay = null

            runCatching { audioCapture?.stop() }
            audioCapture = null

            projectionCallback?.let { cb ->
                runCatching { mediaProjection?.unregisterCallback(cb) }
            }
            projectionCallback = null
            runCatching { mediaProjection?.stop() }
            mediaProjection = null

            val videoFile = tempVideoFile
            val audioFile = tempAudioFile
            var saved = false
            try {
                if (videoFile != null && videoFile.exists() && videoFile.length() > 1024L) {
                    val finalFile = if (audioFile != null && audioFile.exists() && audioFile.length() > 1024L) {
                        muxVideoAndAudio(videoFile, audioFile)
                    } else {
                        videoFile
                    }
                    saved = saveToMovies(finalFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error finalizing recording", e)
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

    private fun muxVideoAndAudio(videoFile: File, audioFile: File): File {
        val finalFile = tempFinalFile ?: File(cacheDir, "lumina_rec_f_${System.currentTimeMillis()}.mp4")
        if (finalFile.exists()) finalFile.delete()

        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        return try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            var videoTrack = -1
            for (i in 0 until videoExtractor.trackCount) {
                val fmt = videoExtractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    videoExtractor.selectTrack(i)
                    videoTrack = i
                    break
                }
            }
            if (videoTrack < 0) return videoFile

            var audioTrack = -1
            runCatching {
                audioExtractor.setDataSource(audioFile.absolutePath)
                for (i in 0 until audioExtractor.trackCount) {
                    val fmt = audioExtractor.getTrackFormat(i)
                    if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                        audioExtractor.selectTrack(i)
                        audioTrack = i
                        break
                    }
                }
            }
            if (audioTrack < 0) return videoFile

            muxer = MediaMuxer(finalFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideo = muxer.addTrack(videoExtractor.getTrackFormat(videoTrack))
            val muxAudio = muxer.addTrack(audioExtractor.getTrackFormat(audioTrack))
            muxer.start()

            val buffer = ByteBuffer.allocateDirect(1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var videoDone = false
            var audioDone = false

            while (!videoDone || !audioDone) {
                val vPts = if (!videoDone) videoExtractor.sampleTime else -1L
                val aPts = if (!audioDone) audioExtractor.sampleTime else -1L
                if (vPts < 0L) videoDone = true
                if (aPts < 0L) audioDone = true
                if (videoDone && audioDone) break

                val writeAudio = !audioDone && (videoDone || aPts <= vPts)
                buffer.clear()
                if (writeAudio) {
                    val size = audioExtractor.readSampleData(buffer, 0)
                    if (size >= 0) {
                        info.set(0, size, audioExtractor.sampleTime, audioExtractor.sampleFlags)
                        muxer.writeSampleData(muxAudio, buffer, info)
                        audioExtractor.advance()
                    } else {
                        audioDone = true
                    }
                } else {
                    val size = videoExtractor.readSampleData(buffer, 0)
                    if (size >= 0) {
                        info.set(0, size, videoExtractor.sampleTime, videoExtractor.sampleFlags)
                        muxer.writeSampleData(muxVideo, buffer, info)
                        videoExtractor.advance()
                    } else {
                        videoDone = true
                    }
                }
            }

            muxer.stop()
            if (finalFile.exists() && finalFile.length() > 1024L) finalFile else videoFile
        } catch (e: Exception) {
            Log.w(TAG, "Muxing failed, falling back to video-only: ${e.message}")
            videoFile
        } finally {
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
            runCatching { muxer?.release() }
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
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { audioCapture?.stop() }
        audioCapture = null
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
        runCatching { tempVideoFile?.delete() }
        runCatching { tempAudioFile?.delete() }
        runCatching { tempFinalFile?.delete() }
        tempVideoFile = null
        tempAudioFile = null
        tempFinalFile = null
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

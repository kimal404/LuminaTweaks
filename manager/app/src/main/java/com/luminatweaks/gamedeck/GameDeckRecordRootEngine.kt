package com.luminatweaks.gamedeck

import android.annotation.SuppressLint
import android.content.AttributionSource
import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Process
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.Keep
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.nio.ByteBuffer
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min
import kotlin.system.exitProcess

/**
 * Privileged screen recording engine launched via `app_process` from the APK.
 * Uses SurfaceControl/DisplayControl display mirroring (or privileged DisplayManager
 * VirtualDisplay on Android 14-16) directly into MediaCodec (H.264) with optional
 * privileged audio capture (REMOTE_SUBMIX + MIC) and a single MediaMuxer.
 */
@Keep
object GameDeckRecordRootEngine {

    private const val SAMPLE_RATE = 48_000
    private const val OUTPUT_CHANNELS = 2
    private const val AUDIO_FRAME_SAMPLES = 960
    private const val AUDIO_BITRATE = 192_000
    private const val AAC_SAMPLES_PER_FRAME = 1024L
    private const val AUDIO_FORMAT_TIMEOUT_MS = 1_200L
    private const val VIDEO_EOS_TIMEOUT_MS = 2_500L
    private const val MAX_PENDING_VIDEO_SAMPLES = 240
    private const val MIN_PTS_STEP_US = 1_000L

    private sealed interface MuxEvent {
        data class VideoFormat(val format: MediaFormat) : MuxEvent
        data class AudioFormat(val format: MediaFormat) : MuxEvent
        data class VideoSample(val data: ByteArray, val ptsUs: Long, val isKeyFrame: Boolean) : MuxEvent
        data class AudioSample(val data: ByteArray) : MuxEvent
        data object AudioUnavailable : MuxEvent
        data object CheckStart : MuxEvent
        data object Finish : MuxEvent
    }

    private data class DisplayInfoSnapshot(
        val width: Int,
        val height: Int,
        val rotation: Int,
        val layerStack: Int,
        val densityDpi: Int
    )

    private var systemContext: Context? = null
    private val sessionLock = Any()
    private var activeSession: ActiveSession? = null

    private class ActiveSession(
        val outputFile: File,
        val displayToken: IBinder?,
        val virtualDisplay: VirtualDisplay?,
        val videoCodec: MediaCodec,
        val inputSurface: Surface,
        val audioCodec: MediaCodec?,
        val systemAudioRecord: AudioRecord?,
        val micAudioRecord: AudioRecord?,
        val actualFps: Int,
        val encoderName: String,
        val initialRotation: Int,
        val internalAudioOk: Boolean,
        val micAudioOk: Boolean,
        val muxerQueue: LinkedBlockingQueue<MuxEvent>,
        val stopRequested: AtomicBoolean = AtomicBoolean(false),
        val paused: AtomicBoolean = AtomicBoolean(false),
        val awaitingResumeKeyFrame: AtomicBoolean = AtomicBoolean(false),
        val muxWriteFailed: AtomicBoolean = AtomicBoolean(false),
        @Volatile var muxStartedWithVideo: Boolean = false,
        @Volatile var videoSamplesWritten: Long = 0L,
        @Volatile var audioSamplesWritten: Long = 0L,
        @Volatile var lastError: String? = null,
        var videoDrainThread: Thread? = null,
        var audioCaptureThread: Thread? = null,
        var muxerThread: Thread? = null,
        var displayTokenIsControl: Boolean = false
    )

    @Keep
    @JvmStatic
    fun main(args: Array<String>) {
        if (args.size < 2) {
            System.err.println("Usage: GameDeckRecordRootEngine <authority> <token>")
            exitProcess(1)
        }
        val authority = args[0]
        val token = args[1]

        bypassHiddenApi()

        @Suppress("DEPRECATION")
        Looper.prepareMainLooper()

        systemContext = initSystemContext()
        if (systemContext == null) {
            System.err.println("Warning: systemContext unavailable, continuing with reflection")
        }

        val binder = EngineBinder()
        val extras = Bundle().apply {
            putBinder(RecordRootIpc.KEY_BRIDGE_BINDER, binder)
        }
        val reply = callProviderExternal(
            authority = authority,
            method = RecordRootIpc.METHOD_HANDSHAKE,
            arg = token,
            extras = extras
        ) ?: exitProcess(3)

        val appToken = reply.getBinder(RecordRootIpc.KEY_APP_TOKEN)
        if (appToken != null) {
            runCatching {
                appToken.linkToDeath({
                    stopActiveSessionInternal()
                    exitProcess(0)
                }, 0)
            }
        }

        Looper.loop()
    }

    private class EngineBinder : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                RecordRootIpc.TX_PING -> {
                    data.enforceInterface(RecordRootIpc.DESCRIPTOR)
                    reply?.writeNoException()
                    reply?.writeInt(1)
                    return true
                }
                RecordRootIpc.TX_START_SESSION -> {
                    data.enforceInterface(RecordRootIpc.DESCRIPTOR)
                    val width = data.readInt()
                    val height = data.readInt()
                    val fps = data.readInt()
                    val bitrateBps = data.readInt()
                    val audioModeKey = data.readString() ?: "off"
                    val outputPath = data.readString().orEmpty()
                    val res = startSessionInternal(width, height, fps, bitrateBps, audioModeKey, outputPath)
                    reply?.writeNoException()
                    reply?.writeInt(if (res.ok) 1 else 0)
                    reply?.writeInt(res.actualFps)
                    reply?.writeInt(if (res.internalAudioOk) 1 else 0)
                    reply?.writeInt(if (res.micAudioOk) 1 else 0)
                    reply?.writeString(res.encoderName)
                    reply?.writeString(res.error)
                    return true
                }
                RecordRootIpc.TX_SET_PAUSED -> {
                    data.enforceInterface(RecordRootIpc.DESCRIPTOR)
                    val wantPaused = data.readInt() != 0
                    val ok = setPausedInternal(wantPaused)
                    reply?.writeNoException()
                    reply?.writeInt(if (ok) 1 else 0)
                    return true
                }
                RecordRootIpc.TX_STOP_SESSION -> {
                    data.enforceInterface(RecordRootIpc.DESCRIPTOR)
                    val res = stopActiveSessionInternal()
                    reply?.writeNoException()
                    reply?.writeInt(if (res.ok) 1 else 0)
                    reply?.writeLong(res.videoFrames)
                    reply?.writeLong(res.audioFrames)
                    reply?.writeLong(res.bytes)
                    reply?.writeInt(res.rotation)
                    reply?.writeString(res.error)
                    return true
                }
                RecordRootIpc.TX_GET_STATS -> {
                    data.enforceInterface(RecordRootIpc.DESCRIPTOR)
                    val s = synchronized(sessionLock) { activeSession }
                    reply?.writeNoException()
                    reply?.writeInt(if (s != null) 1 else 0)
                    reply?.writeLong(s?.videoSamplesWritten ?: 0L)
                    reply?.writeLong(s?.audioSamplesWritten ?: 0L)
                    return true
                }
                RecordRootIpc.TX_SHUTDOWN -> {
                    data.enforceInterface(RecordRootIpc.DESCRIPTOR)
                    stopActiveSessionInternal()
                    exitProcess(0)
                }
            }
            return super.onTransact(code, data, reply, flags)
        }
    }

    private fun startSessionInternal(
        reqWidth: Int,
        reqHeight: Int,
        reqFps: Int,
        bitrateBps: Int,
        audioModeKey: String,
        outputPath: String
    ): RecordRootStartResult = synchronized(sessionLock) {
        if (activeSession != null) {
            return RecordRootStartResult(ok = false, error = "Session already active")
        }
        if (outputPath.isBlank()) {
            return RecordRootStartResult(ok = false, error = "Output path empty")
        }

        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()
        if (outFile.exists()) outFile.delete()

        val displayInfo = readDisplayInfo()
        val targetW = alignDown16(if (reqWidth >= 320) reqWidth else displayInfo.width)
        val targetH = alignDown16(if (reqHeight >= 320) reqHeight else displayInfo.height)
        val safeFps = reqFps.coerceIn(30, 120)
        val safeBitrate = bitrateBps.coerceIn(2_000_000, 24_000_000)

        var videoCodec: MediaCodec? = null
        var inputSurface: Surface? = null
        var displayToken: IBinder? = null
        var displayTokenIsControl = false
        var virtualDisplay: VirtualDisplay? = null
        var mirrorMethod = "none"
        var sysRec: AudioRecord? = null
        var micRec: AudioRecord? = null
        var audioCodec: MediaCodec? = null

        try {
            val prepared = prepareAvcEncoder(targetW, targetH, safeFps, safeBitrate)
            videoCodec = prepared.first
            inputSurface = prepared.second
            val actualFps = prepared.third
            val encoderName = runCatching { videoCodec.name }.getOrDefault("avc")

            // Tier 1/2: SurfaceControl or DisplayControl mirror display.
            val created = createMirrorDisplay(
                surface = inputSurface,
                layerStack = displayInfo.layerStack,
                deviceW = displayInfo.width,
                deviceH = displayInfo.height,
                targetW = targetW,
                targetH = targetH
            )
            displayToken = created.first
            displayTokenIsControl = created.second
            if (displayToken != null) {
                mirrorMethod = if (displayTokenIsControl) "DisplayControl" else "SurfaceControl"
            } else {
                // Tier 3 (Android 14-16 where SurfaceControl.createDisplay was removed):
                // Create a privileged VirtualDisplay via system DisplayManager (no MediaProjection popup).
                virtualDisplay = createPrivilegedVirtualDisplay(
                    targetW = targetW,
                    targetH = targetH,
                    dpi = displayInfo.densityDpi,
                    surface = inputSurface
                )
                if (virtualDisplay != null) {
                    mirrorMethod = "DisplayManagerVD"
                } else {
                    throw IllegalStateException("Mirror display unavailable (SurfaceControl/DisplayControl/DisplayManager)")
                }
            }

            // Audio setup without MediaProjection.
            val wantInternal = audioModeKey == "internal" || audioModeKey == "both"
            val wantMic = audioModeKey == "mic" || audioModeKey == "both"

            if (wantInternal) {
                sysRec = tryOpenInternalAudioRecord()
            }
            if (wantMic) {
                micRec = tryOpenMicAudioRecord()
            }
            val internalOk = sysRec != null
            val micOk = micRec != null

            if (internalOk || micOk) {
                audioCodec = prepareAacEncoder()
            }

            val queue = LinkedBlockingQueue<MuxEvent>(320)
            val session = ActiveSession(
                outputFile = outFile,
                displayToken = displayToken,
                virtualDisplay = virtualDisplay,
                displayTokenIsControl = displayTokenIsControl,
                videoCodec = videoCodec,
                inputSurface = inputSurface,
                audioCodec = audioCodec,
                systemAudioRecord = sysRec,
                micAudioRecord = micRec,
                actualFps = actualFps,
                encoderName = encoderName,
                initialRotation = displayInfo.rotation,
                internalAudioOk = internalOk,
                micAudioOk = micOk,
                muxerQueue = queue
            )

            // Start encoder and muxer before signaling active.
            startMuxerWriter(session, initialExpectAudio = (audioCodec != null))
            videoCodec.start()
            startVideoDrainThread(session)

            if (audioCodec != null) {
                audioCodec.start()
                startAudioCaptureThread(session)
            }

            activeSession = session
            System.out.println(
                "Started mirror=$mirrorMethod engine=$encoderName size=${targetW}x${targetH}@${actualFps}fps br=$safeBitrate rot=${displayInfo.rotation} stack=${displayInfo.layerStack} internal=$internalOk mic=$micOk"
            )
            RecordRootStartResult(
                ok = true,
                actualFps = actualFps,
                internalAudioOk = internalOk,
                micAudioOk = micOk,
                encoderName = encoderName
            )
        } catch (t: Throwable) {
            val cause = (t as? InvocationTargetException)?.targetException ?: t
            val msg = "${cause.javaClass.simpleName}: ${cause.message}"
            System.err.println("Start failed: $msg")
            runCatching { virtualDisplay?.release() }
            if (displayToken != null) {
                destroyMirrorDisplay(displayToken, displayTokenIsControl)
            }
            runCatching { sysRec?.stop() }
            runCatching { sysRec?.release() }
            runCatching { micRec?.stop() }
            runCatching { micRec?.release() }
            runCatching { audioCodec?.stop() }
            runCatching { audioCodec?.release() }
            runCatching { videoCodec?.stop() }
            runCatching { videoCodec?.release() }
            runCatching { inputSurface?.release() }
            runCatching { outFile.delete() }
            RecordRootStartResult(ok = false, error = msg)
        }
    }

    private fun setPausedInternal(wantPaused: Boolean): Boolean {
        val session = synchronized(sessionLock) { activeSession } ?: return false
        if (wantPaused) {
            session.paused.set(true)
        } else {
            session.awaitingResumeKeyFrame.set(true)
            runCatching {
                val sync = Bundle().apply {
                    putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
                }
                session.videoCodec.setParameters(sync)
            }
            session.paused.set(false)
        }
        return true
    }

    private fun stopActiveSessionInternal(): RecordRootStopResult {
        val session = synchronized(sessionLock) {
            val s = activeSession
            activeSession = null
            s
        } ?: return RecordRootStopResult(ok = false, error = "No active session")

        session.stopRequested.set(true)
        session.paused.set(false)

        runCatching { session.virtualDisplay?.release() }
        if (session.displayToken != null) {
            destroyMirrorDisplay(session.displayToken, session.displayTokenIsControl)
        }

        runCatching { session.systemAudioRecord?.stop() }
        runCatching { session.micAudioRecord?.stop() }
        runCatching { session.audioCaptureThread?.join(2_500L) }
        runCatching { session.videoDrainThread?.join(VIDEO_EOS_TIMEOUT_MS + 1_500L) }

        runCatching { session.muxerQueue.put(MuxEvent.Finish) }
        runCatching { session.muxerThread?.join(3_000L) }

        runCatching { session.systemAudioRecord?.release() }
        runCatching { session.micAudioRecord?.release() }
        runCatching { session.audioCodec?.stop() }
        runCatching { session.audioCodec?.release() }
        runCatching { session.videoCodec.stop() }
        runCatching { session.videoCodec.release() }
        runCatching { session.inputSurface.release() }

        val bytes = if (session.outputFile.exists()) session.outputFile.length() else 0L
        val ok = session.muxStartedWithVideo && !session.muxWriteFailed.get() && bytes > 1024L
        if (ok) {
            runCatching {
                Runtime.getRuntime().exec(arrayOf("chmod", "644", session.outputFile.absolutePath)).waitFor()
            }
        }
        System.out.println(
            "Stopped ok=$ok videoFrames=${session.videoSamplesWritten} audioFrames=${session.audioSamplesWritten} bytes=$bytes err=${session.lastError}"
        )
        return RecordRootStopResult(
            ok = ok,
            videoFrames = session.videoSamplesWritten,
            audioFrames = session.audioSamplesWritten,
            bytes = bytes,
            rotation = session.initialRotation,
            error = session.lastError
        )
    }

    private fun prepareAvcEncoder(
        width: Int,
        height: Int,
        preferredFps: Int,
        bitrateBps: Int
    ): Triple<MediaCodec, Surface, Int> {
        val fpsCandidates = buildList {
            add(preferredFps)
            if (preferredFps > 90) add(90)
            if (preferredFps > 60) add(60)
            if (preferredFps > 30) add(30)
        }
        var lastError: Throwable? = null
        for (fps in fpsCandidates) {
            val framePeriodUs = (1_000_000L / fps.coerceAtLeast(15)).coerceAtLeast(8_333L)
            val profiles = listOf(true, false)
            for (tuned in profiles) {
                var codec: MediaCodec? = null
                var surface: Surface? = null
                try {
                    val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                        setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
                        setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                        setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, framePeriodUs)
                        if (tuned) {
                            setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
                            setInteger(MediaFormat.KEY_PRIORITY, 1)
                            setFloat("max-fps-to-encoder", fps.toFloat())
                        }
                    }
                    codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                    codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    surface = codec.createInputSurface()
                    return Triple(codec, surface, fps)
                } catch (t: Throwable) {
                    lastError = t
                    runCatching { surface?.release() }
                    runCatching { codec?.release() }
                }
            }
        }
        throw lastError ?: IllegalStateException("AVC encoder configure failed")
    }

    private fun prepareAacEncoder(): MediaCodec {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            SAMPLE_RATE,
            OUTPUT_CHANNELS
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, AUDIO_FRAME_SAMPLES * OUTPUT_CHANNELS * 2)
        }
        return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryOpenInternalAudioRecord(): AudioRecord? {
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(AUDIO_FRAME_SAMPLES * OUTPUT_CHANNELS * 2 * 2)
            val bufferSize = max(minBuf * 2, AUDIO_FRAME_SAMPLES * OUTPUT_CHANNELS * 2 * 4)
            val rec = buildPrivilegedAudioRecord(
                source = MediaRecorder.AudioSource.REMOTE_SUBMIX,
                channelMask = AudioFormat.CHANNEL_IN_STEREO,
                bufferSize = bufferSize
            )
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                val st = rec.state
                rec.release()
                System.err.println("REMOTE_SUBMIX AudioRecord not initialized (state=$st)")
                return null
            }
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                val rst = rec.recordingState
                rec.release()
                System.err.println("REMOTE_SUBMIX AudioRecord not recording (recState=$rst)")
                return null
            }
            System.out.println("REMOTE_SUBMIX AudioRecord ready (buf=$bufferSize)")
            rec
        } catch (t: Throwable) {
            System.err.println("REMOTE_SUBMIX unavailable: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryOpenMicAudioRecord(): AudioRecord? {
        return try {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(AUDIO_FRAME_SAMPLES * 2 * 2)
            val bufferSize = max(minBuf * 2, AUDIO_FRAME_SAMPLES * 2 * 4)
            val rec = buildPrivilegedAudioRecord(
                source = MediaRecorder.AudioSource.MIC,
                channelMask = AudioFormat.CHANNEL_IN_MONO,
                bufferSize = bufferSize
            )
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                val st = rec.state
                rec.release()
                System.err.println("MIC AudioRecord not initialized (state=$st)")
                return null
            }
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                val rst = rec.recordingState
                rec.release()
                System.err.println("MIC AudioRecord not recording (recState=$rst)")
                return null
            }
            System.out.println("MIC AudioRecord ready (buf=$bufferSize)")
            rec
        } catch (t: Throwable) {
            System.err.println("MIC unavailable: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun buildPrivilegedAudioRecord(
        source: Int,
        channelMask: Int,
        bufferSize: Int
    ): AudioRecord {
        val builder = AudioRecord.Builder()
            .setAudioSource(source)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(channelMask)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
        val ctx = systemContext
        if (ctx != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                builder.javaClass.getMethod("setContext", Context::class.java).invoke(builder, ctx)
            }
        }
        return builder.build()
    }

    private fun startVideoDrainThread(session: ActiveSession) {
        val codec = session.videoCodec
        val queue = session.muxerQueue
        val framePeriodUs = (1_000_000L / session.actualFps.coerceAtLeast(15)).coerceAtLeast(8_333L)
        session.videoDrainThread = Thread({
            val info = MediaCodec.BufferInfo()
            var eosSignaled = false
            var eosDeadlineMs = 0L
            var basePtsUs: Long? = null
            var pausedOffsetUs = 0L
            var lastPtsUs = -1L

            try {
                while (true) {
                    if (session.stopRequested.get() && !eosSignaled) {
                        eosSignaled = true
                        eosDeadlineMs = SystemClock.elapsedRealtime() + VIDEO_EOS_TIMEOUT_MS
                        runCatching { codec.signalEndOfInputStream() }
                    }
                    if (eosSignaled && SystemClock.elapsedRealtime() >= eosDeadlineMs) {
                        break
                    }
                    val outIndex = try {
                        codec.dequeueOutputBuffer(info, 50_000L)
                    } catch (e: Exception) {
                        session.lastError = e.message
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
                            val isKey = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            if (!isConfig && info.size > 0 && !session.paused.get()) {
                                val rawPts = info.presentationTimeUs
                                val shouldEmit = if (session.awaitingResumeKeyFrame.get()) {
                                    if (isKey) {
                                        session.awaitingResumeKeyFrame.set(false)
                                        val base = basePtsUs
                                        if (base != null && lastPtsUs >= 0L) {
                                            pausedOffsetUs = (rawPts - base) - (lastPtsUs + framePeriodUs)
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
                                        if (relPts <= lastPtsUs) {
                                            relPts = lastPtsUs + MIN_PTS_STEP_US
                                        }
                                        lastPtsUs = relPts
                                        queue.offer(MuxEvent.VideoSample(packet, relPts, isKey), 200L, TimeUnit.MILLISECONDS)
                                    }
                                }
                            }
                            runCatching { codec.releaseOutputBuffer(outIndex, false) }
                            if (isEos) break
                        }
                    }
                }
            } catch (e: Exception) {
                session.lastError = e.message
            }
        }, "LuminaRoot-VideoDrain").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
    }

    private fun startAudioCaptureThread(session: ActiveSession) {
        val sysRec = session.systemAudioRecord
        val micRec = session.micAudioRecord
        val codec = session.audioCodec ?: return
        val queue = session.muxerQueue
        session.audioCaptureThread = Thread({
            val sysBuf = ShortArray(AUDIO_FRAME_SAMPLES * OUTPUT_CHANNELS)
            val micBuf = ShortArray(AUDIO_FRAME_SAMPLES)
            val mixBuf = ShortArray(AUDIO_FRAME_SAMPLES * OUTPUT_CHANNELS)
            var formatEmitted = false
            var ptsUs = 0L

            fun drainAudio(eos: Boolean) {
                val info = MediaCodec.BufferInfo()
                var sawEos = false
                var retries = 0
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(info, if (eos) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!eos || sawEos || ++retries >= 60) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!formatEmitted) {
                                formatEmitted = true
                                queue.offer(MuxEvent.AudioFormat(codec.outputFormat))
                            }
                        }
                        outIdx >= 0 -> {
                            val buf = codec.getOutputBuffer(outIdx)
                            if (buf != null && info.size > 0 && formatEmitted &&
                                (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                val pkt = ByteArray(info.size)
                                buf.get(pkt)
                                queue.offer(MuxEvent.AudioSample(pkt), 50L, TimeUnit.MILLISECONDS)
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawEos = true
                            codec.releaseOutputBuffer(outIdx, false)
                            if (sawEos) break
                        }
                    }
                }
            }

            try {
                while (!session.stopRequested.get()) {
                    var sysSamples = 0
                    var micSamples = 0
                    if (sysRec != null) {
                        sysSamples = runCatching {
                            sysRec.read(sysBuf, 0, sysBuf.size, AudioRecord.READ_BLOCKING)
                        }.getOrDefault(0).coerceAtLeast(0)
                    }
                    if (micRec != null) {
                        val mode = if (sysRec != null) AudioRecord.READ_NON_BLOCKING else AudioRecord.READ_BLOCKING
                        micSamples = runCatching {
                            micRec.read(micBuf, 0, micBuf.size, mode)
                        }.getOrDefault(0).coerceAtLeast(0)
                    }
                    if (session.paused.get()) {
                        drainAudio(false)
                        if (sysSamples == 0 && micSamples == 0) Thread.sleep(10L)
                        continue
                    }
                    if (sysSamples == 0 && micSamples == 0) {
                        Thread.sleep(5L)
                        drainAudio(false)
                        continue
                    }

                    val frameCount = max(sysSamples / OUTPUT_CHANNELS, micSamples).coerceAtMost(AUDIO_FRAME_SAMPLES)
                    val sysFrames = sysSamples / OUTPUT_CHANNELS
                    for (i in 0 until frameCount) {
                        val sl = if (i < sysFrames) sysBuf[i * 2].toFloat() else 0f
                        val sr = if (i < sysFrames) sysBuf[i * 2 + 1].toFloat() else 0f
                        val mc = if (i < micSamples) micBuf[i].toFloat() else 0f
                        val l: Float
                        val r: Float
                        when {
                            sysRec != null && micRec != null -> {
                                l = (sl * 0.72f) + (mc * 0.72f)
                                r = (sr * 0.72f) + (mc * 0.72f)
                            }
                            sysRec != null -> {
                                l = sl; r = sr
                            }
                            else -> {
                                l = mc; r = mc
                            }
                        }
                        mixBuf[i * 2] = min(32767f, max(-32768f, l)).toInt().toShort()
                        mixBuf[i * 2 + 1] = min(32767f, max(-32768f, r)).toInt().toShort()
                    }

                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val byteLimit = min(frameCount * OUTPUT_CHANNELS * 2, inBuf.capacity())
                            var bi = 0
                            while (bi + 1 < byteLimit) {
                                val sample = mixBuf[bi / 2].toInt()
                                inBuf.put((sample and 0xFF).toByte())
                                inBuf.put(((sample shr 8) and 0xFF).toByte())
                                bi += 2
                            }
                            codec.queueInputBuffer(inIdx, 0, bi, ptsUs, 0)
                            ptsUs += (frameCount * 1_000_000L) / SAMPLE_RATE
                        }
                    }
                    drainAudio(false)
                }

                repeat(30) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        return@repeat
                    }
                    drainAudio(false)
                }
                drainAudio(true)
            } catch (_: InterruptedException) {
            } catch (t: Throwable) {
                System.err.println("Audio loop error: ${t.message}")
            } finally {
                if (!formatEmitted) {
                    queue.offer(MuxEvent.AudioUnavailable)
                }
            }
        }, "LuminaRoot-Audio").apply {
            priority = Thread.NORM_PRIORITY + 1
            start()
        }
    }

    private fun startMuxerWriter(session: ActiveSession, initialExpectAudio: Boolean) {
        val queue = session.muxerQueue
        val outputFile = session.outputFile
        session.muxerThread = Thread({
            val muxer = try {
                MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            } catch (e: Exception) {
                session.lastError = e.message
                session.muxWriteFailed.set(true)
                session.stopRequested.set(true)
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
            var writeBuf = ByteBuffer.allocateDirect(2 * 1024 * 1024)

            fun ensureBuf(size: Int): ByteBuffer {
                if (writeBuf.capacity() < size) {
                    writeBuf = ByteBuffer.allocateDirect(size)
                }
                writeBuf.clear()
                return writeBuf
            }

            fun writeVideo(sample: MuxEvent.VideoSample) {
                if (!started || videoTrack < 0 || session.muxWriteFailed.get()) return
                if (!videoAnchored && !sample.isKeyFrame) return
                val pts = if (sample.ptsUs <= lastVideoPts) lastVideoPts + MIN_PTS_STEP_US else sample.ptsUs
                lastVideoPts = pts
                videoAnchored = true
                val target = ensureBuf(sample.data.size)
                target.put(sample.data)
                target.flip()
                info.set(0, sample.data.size, pts, if (sample.isKeyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                runCatching {
                    muxer.writeSampleData(videoTrack, target, info)
                    session.videoSamplesWritten++
                }.onFailure { err ->
                    if (!session.muxWriteFailed.getAndSet(true)) {
                        session.lastError = err.message
                        session.stopRequested.set(true)
                    }
                }
            }

            fun tryStart() {
                if (started || videoTrack < 0) return
                val audioReady = !expectAudio ||
                    audioTrack >= 0 ||
                    (videoFormatAtMs > 0L && SystemClock.elapsedRealtime() - videoFormatAtMs >= AUDIO_FORMAT_TIMEOUT_MS)
                if (!audioReady) return
                if (expectAudio && audioTrack < 0) expectAudio = false
                runCatching {
                    muxer.start()
                    started = true
                    session.muxStartedWithVideo = true
                }.onFailure { err ->
                    session.lastError = err.message
                    session.muxWriteFailed.set(true)
                    session.stopRequested.set(true)
                    return
                }
                while (pendingVideo.isNotEmpty()) {
                    writeVideo(pendingVideo.removeFirst())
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
                                videoTrack = muxer.addTrack(event.format)
                                videoFormatAtMs = SystemClock.elapsedRealtime()
                                tryStart()
                            }
                        }
                        is MuxEvent.AudioFormat -> {
                            if (audioTrack < 0 && !started) {
                                audioTrack = muxer.addTrack(event.format)
                                tryStart()
                            }
                        }
                        MuxEvent.AudioUnavailable -> {
                            expectAudio = false
                            tryStart()
                        }
                        MuxEvent.CheckStart -> tryStart()
                        is MuxEvent.VideoSample -> {
                            tryStart()
                            if (started) {
                                writeVideo(event)
                            } else {
                                if (pendingVideo.size >= MAX_PENDING_VIDEO_SAMPLES) {
                                    pendingVideo.removeFirst()
                                }
                                pendingVideo.addLast(event)
                            }
                        }
                        is MuxEvent.AudioSample -> {
                            if (started && audioTrack >= 0 && videoAnchored && !session.muxWriteFailed.get()) {
                                val pts = (audioFramesWritten * AAC_SAMPLES_PER_FRAME * 1_000_000L) / SAMPLE_RATE.toLong()
                                audioFramesWritten++
                                val target = ensureBuf(event.data.size)
                                target.put(event.data)
                                target.flip()
                                info.set(0, event.data.size, pts, 0)
                                runCatching {
                                    muxer.writeSampleData(audioTrack, target, info)
                                    session.audioSamplesWritten++
                                }.onFailure { err ->
                                    if (!session.muxWriteFailed.getAndSet(true)) {
                                        session.lastError = err.message
                                        session.stopRequested.set(true)
                                    }
                                }
                            }
                        }
                        MuxEvent.Finish -> break
                    }
                }
            } catch (e: Exception) {
                session.lastError = e.message
                session.muxWriteFailed.set(true)
            } finally {
                pendingVideo.clear()
                if (started) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
        }, "LuminaRoot-Mux").apply { start() }
    }

    private fun readDisplayInfo(): DisplayInfoSnapshot {
        return runCatching {
            val dmgCls = Class.forName("android.hardware.display.DisplayManagerGlobal")
            val dmg = dmgCls.getMethod("getInstance").invoke(null)
            val info = dmgCls.getMethod("getDisplayInfo", Int::class.javaPrimitiveType).invoke(dmg, 0)
                ?: throw IllegalStateException("getDisplayInfo(0) returned null")
            val cls = info.javaClass
            val w = cls.getField("logicalWidth").getInt(info).coerceAtLeast(320)
            val h = cls.getField("logicalHeight").getInt(info).coerceAtLeast(320)
            val rot = cls.getField("rotation").getInt(info)
            val stack = runCatching { cls.getField("layerStack").getInt(info) }.getOrDefault(0)
            val dpi = runCatching { cls.getField("logicalDensityDpi").getInt(info) }.getOrDefault(420).coerceAtLeast(120)
            DisplayInfoSnapshot(w, h, rot, stack, dpi)
        }.getOrElse {
            DisplayInfoSnapshot(1080, 2400, 0, 0, 420)
        }
    }

    private fun createPrivilegedVirtualDisplay(
        targetW: Int,
        targetH: Int,
        dpi: Int,
        surface: Surface
    ): VirtualDisplay? {
        val ctx = systemContext ?: run {
            System.err.println("createPrivilegedVirtualDisplay: systemContext null")
            return null
        }
        val dm = ctx.getSystemService(DisplayManager::class.java) ?: run {
            System.err.println("createPrivilegedVirtualDisplay: DisplayManager null")
            return null
        }
        return try {
            val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC
            val vd = dm.createVirtualDisplay(
                "lumina_rec",
                targetW,
                targetH,
                dpi.coerceAtLeast(120),
                surface,
                flags
            )
            if (vd == null) {
                System.err.println("createPrivilegedVirtualDisplay returned null")
            } else {
                System.out.println("createPrivilegedVirtualDisplay ok size=${targetW}x${targetH} dpi=$dpi")
            }
            vd
        } catch (t: Throwable) {
            System.err.println("createPrivilegedVirtualDisplay failed: ${t.javaClass.simpleName}: ${t.message}")
            null
        }
    }

    private fun createMirrorDisplay(
        surface: Surface,
        layerStack: Int,
        deviceW: Int,
        deviceH: Int,
        targetW: Int,
        targetH: Int
    ): Pair<IBinder?, Boolean> {
        // Attempt 1: SurfaceControl.createDisplay (Android 10-13 and many 14-15 builds)
        val scCls = runCatching { Class.forName("android.view.SurfaceControl") }.getOrNull()
        var token: IBinder? = null
        var isDisplayControl = false

        if (scCls != null) {
            token = runCatching {
                scCls.getMethod("createDisplay", String::class.java, Boolean::class.javaPrimitiveType)
                    .invoke(null, "lumina_rec", false) as? IBinder
            }.getOrNull()
        }

        // Attempt 2: DisplayControl.createDisplay (Android 14+ when removed from SurfaceControl)
        if (token == null) {
            val dcCls = runCatching { Class.forName("com.android.server.display.DisplayControl") }.getOrNull()
            if (dcCls != null) {
                token = runCatching {
                    dcCls.getMethod("createDisplay", String::class.java, Boolean::class.javaPrimitiveType)
                        .invoke(null, "lumina_rec", false) as? IBinder
                }.getOrNull()
                if (token != null) isDisplayControl = true
            }
        }

        if (token == null || scCls == null) return null to false

        val srcRect = Rect(0, 0, deviceW, deviceH)
        val dstRect = Rect(0, 0, targetW, targetH)
        val configured = runCatching {
            scCls.getMethod("openTransaction").invoke(null)
            try {
                scCls.getMethod("setDisplaySurface", IBinder::class.java, Surface::class.java)
                    .invoke(null, token, surface)
                scCls.getMethod(
                    "setDisplayProjection",
                    IBinder::class.java,
                    Int::class.javaPrimitiveType,
                    Rect::class.java,
                    Rect::class.java
                ).invoke(null, token, 0, srcRect, dstRect)
                scCls.getMethod("setDisplayLayerStack", IBinder::class.java, Int::class.javaPrimitiveType)
                    .invoke(null, token, layerStack)
            } finally {
                scCls.getMethod("closeTransaction").invoke(null)
            }
            true
        }.getOrElse { err ->
            System.err.println("SurfaceControl transaction failed: ${err.message}")
            false
        }

        if (!configured) {
            destroyMirrorDisplay(token, isDisplayControl)
            return null to false
        }
        return token to isDisplayControl
    }

    private fun destroyMirrorDisplay(token: IBinder, isDisplayControl: Boolean) {
        if (isDisplayControl) {
            runCatching {
                val dcCls = Class.forName("com.android.server.display.DisplayControl")
                dcCls.getMethod("destroyDisplay", IBinder::class.java).invoke(null, token)
            }
        } else {
            runCatching {
                val scCls = Class.forName("android.view.SurfaceControl")
                scCls.getMethod("destroyDisplay", IBinder::class.java).invoke(null, token)
            }
        }
    }

    private fun alignDown16(value: Int): Int = (value and 15.inv()).coerceAtLeast(320)

    private fun callProviderExternal(
        authority: String,
        method: String,
        arg: String,
        extras: Bundle
    ): Bundle? {
        val iam = getActivityManagerService() ?: return null
        val userId = getCurrentUserId()
        val holderToken = Binder()
        var acquired = false
        try {
            val holder = acquireExternalProvider(iam, authority, userId, holderToken) ?: return null
            acquired = true
            val provider = holder.javaClass.getField("provider").get(holder) ?: return null
            return invokeIContentProviderCall(provider, authority, method, arg, extras)
        } catch (t: Throwable) {
            val cause = (t as? InvocationTargetException)?.targetException ?: t
            System.err.println("Record handshake failed: ${cause.javaClass.simpleName}: ${cause.message}")
            return null
        } finally {
            if (acquired) releaseExternalProvider(iam, authority, holderToken, userId)
        }
    }

    private fun getActivityManagerService(): Any? {
        runCatching {
            val amClass = Class.forName("android.app.ActivityManager")
            val svc = amClass.getMethod("getService").invoke(null)
            if (svc != null) return svc
        }
        return runCatching {
            val sm = Class.forName("android.os.ServiceManager")
            val binder = sm.getMethod("getService", String::class.java).invoke(null, "activity") as? IBinder
                ?: return null
            val stub = Class.forName("android.app.IActivityManager\$Stub")
            stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
        }.getOrNull()
    }

    private fun getCurrentUserId(): Int = runCatching {
        (Class.forName("android.app.ActivityManager").getMethod("getCurrentUser").invoke(null) as? Int) ?: 0
    }.getOrDefault(0)

    private fun acquireExternalProvider(iam: Any, authority: String, userId: Int, token: IBinder): Any? {
        val cls = iam.javaClass
        val m4 = runCatching {
            cls.getMethod(
                "getContentProviderExternal",
                String::class.java,
                Int::class.javaPrimitiveType,
                IBinder::class.java,
                String::class.java
            )
        }.getOrNull()
        if (m4 != null) return m4.invoke(iam, authority, userId, token, "*lumina_rec*")
        return cls.getMethod(
            "getContentProviderExternal",
            String::class.java,
            Int::class.javaPrimitiveType,
            IBinder::class.java
        ).invoke(iam, authority, userId, token)
    }

    private fun releaseExternalProvider(iam: Any, authority: String, token: IBinder, userId: Int) {
        val cls = iam.javaClass
        val ok = runCatching {
            cls.getMethod(
                "removeContentProviderExternalAsUser",
                String::class.java,
                IBinder::class.java,
                Int::class.javaPrimitiveType
            ).invoke(iam, authority, token, userId)
            true
        }.getOrDefault(false)
        if (!ok) {
            runCatching {
                cls.getMethod("removeContentProviderExternal", String::class.java, IBinder::class.java)
                    .invoke(iam, authority, token)
            }
        }
    }

    private fun invokeIContentProviderCall(
        provider: Any,
        authority: String,
        method: String,
        arg: String,
        extras: Bundle
    ): Bundle? {
        val callingPkg = if (Process.myUid() == Process.ROOT_UID) "root" else "com.android.shell"
        val callMethods: List<Method> = provider.javaClass.methods.filter { it.name == "call" }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mAttr = callMethods.firstOrNull { m ->
                val p = m.parameterTypes
                p.size == 5 &&
                    p[0].name == "android.content.AttributionSource" &&
                    p[1] == String::class.java &&
                    p[2] == String::class.java &&
                    p[3] == String::class.java &&
                    p[4] == Bundle::class.java
            }
            if (mAttr != null) {
                val attrSource = AttributionSource.Builder(Process.myUid()).setPackageName(callingPkg).build()
                return mAttr.invoke(provider, attrSource, authority, method, arg, extras) as? Bundle
            }
        }
        val m6 = callMethods.firstOrNull { it.parameterTypes.size == 6 && it.parameterTypes[0] == String::class.java && it.parameterTypes[5] == Bundle::class.java }
        if (m6 != null) return m6.invoke(provider, callingPkg, null, authority, method, arg, extras) as? Bundle
        val m5 = callMethods.firstOrNull { it.parameterTypes.size == 5 && it.parameterTypes[0] == String::class.java && it.parameterTypes[4] == Bundle::class.java }
        if (m5 != null) return m5.invoke(provider, callingPkg, authority, method, arg, extras) as? Bundle
        val m4 = callMethods.firstOrNull { it.parameterTypes.size == 4 && it.parameterTypes[0] == String::class.java && it.parameterTypes[3] == Bundle::class.java }
        if (m4 != null) return m4.invoke(provider, callingPkg, method, arg, extras) as? Bundle
        throw NoSuchMethodException("No compatible IContentProvider.call() found")
    }

    private fun bypassHiddenApi() {
        runCatching {
            val vmRuntimeClass = Class.forName("dalvik.system.VMRuntime")
            val runtime = vmRuntimeClass.getDeclaredMethod("getRuntime").invoke(null)
            vmRuntimeClass.getDeclaredMethod("setHiddenApiExemptions", Array<String>::class.java)
                .invoke(runtime, arrayOf("L"))
        }
    }

    private fun initSystemContext(): Context? = runCatching {
        val atClass = Class.forName("android.app.ActivityThread")
        val thread = atClass.getDeclaredMethod("systemMain").invoke(null)
        atClass.getDeclaredMethod("getSystemContext").invoke(thread) as? Context
    }.getOrNull()
}

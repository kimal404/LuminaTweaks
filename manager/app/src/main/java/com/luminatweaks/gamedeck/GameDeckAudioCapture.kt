package com.luminatweaks.gamedeck

import androidx.compose.ui.res.stringResource
import com.luminatweaks.R
import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

enum class ScreenRecordAudioMode(val key: String, val label: String) {
    OFF("off", "Mati"),
    INTERNAL("internal", "Internal"),
    MIC("mic", "Mic"),
    INTERNAL_AND_MIC("both", "Semua");

    @androidx.compose.runtime.Composable
    fun localizedLabel(): String = stringResource(
        when (this) {
            OFF -> R.string.opt_off
            INTERNAL -> R.string.deck_audio_internal
            MIC -> R.string.deck_audio_mic
            INTERNAL_AND_MIC -> R.string.deck_audio_both
        }
    )

    val needsRecordAudioPermission: Boolean
        get() = this != OFF

    val usesInternal: Boolean
        get() = this == INTERNAL || this == INTERNAL_AND_MIC

    val usesMic: Boolean
        get() = this == MIC || this == INTERNAL_AND_MIC

    companion object {
        fun defaultMode(): ScreenRecordAudioMode =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) INTERNAL else OFF

        fun fromKey(raw: String?): ScreenRecordAudioMode {
            val parsed = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: defaultMode()
            return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && parsed.usesInternal) {
                if (parsed == INTERNAL_AND_MIC) MIC else OFF
            } else {
                parsed
            }
        }
    }
}

internal class GameDeckAudioCapture(
    private val mediaProjection: MediaProjection,
    private val mode: ScreenRecordAudioMode,
    private val outputFile: File
) {
    companion object {
        private const val TAG = "GameDeckAudioCapture"
        private const val SAMPLE_RATE = 48_000
        private const val OUTPUT_CHANNELS = 2
        private const val FRAME_SAMPLES = 960
        private const val AUDIO_BITRATE = 192_000
    }

    private var systemAudioRecord: AudioRecord? = null
    private var micAudioRecord: AudioRecord? = null
    private var encoder: MediaCodec? = null
    private var muxer: MediaMuxer? = null

    private var audioTrackIndex = -1
    private var muxerStarted = false
    private var captureThread: Thread? = null

    private val running = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val stopped = AtomicBoolean(false)

    @Volatile
    private var systemCaptureAvailable = false

    @Volatile
    private var microphoneAvailable = false

    fun start(): Boolean {
        if (mode == ScreenRecordAudioMode.OFF || running.get()) return false
        return try {
            outputFile.parentFile?.mkdirs()
            setupAudioRecords()
            if (!systemCaptureAvailable && !microphoneAvailable) {
                Log.w(TAG, "No audio source initialized for mode=$mode")
                releaseAudioRecords()
                return false
            }
            setupEncoder()
            running.set(true)
            paused.set(false)
            stopped.set(false)
            captureThread = Thread({ captureLoop() }, "Lumina-AudioCapture").apply {
                priority = Thread.NORM_PRIORITY + 1
                start()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start audio capture", e)
            releaseEverything()
            false
        }
    }

    fun setPaused(isPaused: Boolean) {
        paused.set(isPaused)
    }

    fun stop() {
        if (!running.getAndSet(false)) {
            if (!stopped.get()) releaseEverything()
            return
        }
        runCatching { systemAudioRecord?.stop() }
        runCatching { micAudioRecord?.stop() }
        runCatching { captureThread?.join(3000L) }
        captureThread = null
        releaseEverything()
    }

    private fun setupAudioRecords() {
        if (mode.usesInternal) setupSystemAudioRecord()
        if (mode.usesMic) setupMicrophoneRecord()
    }

    @SuppressLint("MissingPermission")
    private fun setupSystemAudioRecord() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val captureConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()

            val audioFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                .build()

            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSize = max(minBuf * 2, FRAME_SAMPLES * OUTPUT_CHANNELS * 2 * 4)

            val record = AudioRecord.Builder()
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferSize)
                .setAudioPlaybackCaptureConfig(captureConfig)
                .build()

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return
            }
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                record.release()
                return
            }
            systemAudioRecord = record
            systemCaptureAvailable = true
        } catch (e: Exception) {
            Log.w(TAG, "System audio capture unavailable: ${e.message}")
            systemAudioRecord = null
            systemCaptureAvailable = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun setupMicrophoneRecord() {
        try {
            val audioFormat = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()

            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSize = max(minBuf * 2, FRAME_SAMPLES * 2 * 4)

            val record = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferSize)
                .build()

            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                return
            }
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                record.release()
                return
            }
            micAudioRecord = record
            microphoneAvailable = true
        } catch (e: Exception) {
            Log.w(TAG, "Mic capture unavailable: ${e.message}")
            micAudioRecord = null
            microphoneAvailable = false
        }
    }

    private fun setupEncoder() {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            SAMPLE_RATE,
            OUTPUT_CHANNELS
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, FRAME_SAMPLES * OUTPUT_CHANNELS * 2)
        }

        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        audioTrackIndex = -1
        muxerStarted = false
    }

    private fun captureLoop() {
        val systemBuffer = ShortArray(FRAME_SAMPLES * OUTPUT_CHANNELS)
        val micBuffer = ShortArray(FRAME_SAMPLES)
        val outputBuffer = ShortArray(FRAME_SAMPLES * OUTPUT_CHANNELS)
        var presentationTimeUs = 0L

        try {
            while (running.get()) {
                var systemSamples = 0
                var micSamples = 0

                if (systemCaptureAvailable) {
                    val record = systemAudioRecord
                    if (record != null) {
                        val read = runCatching {
                            record.read(systemBuffer, 0, systemBuffer.size, AudioRecord.READ_BLOCKING)
                        }.getOrDefault(0)
                        systemSamples = read.coerceAtLeast(0)
                    }
                }

                if (microphoneAvailable) {
                    val record = micAudioRecord
                    if (record != null) {
                        val readMode = if (systemCaptureAvailable) {
                            AudioRecord.READ_NON_BLOCKING
                        } else {
                            AudioRecord.READ_BLOCKING
                        }
                        val read = runCatching {
                            record.read(micBuffer, 0, micBuffer.size, readMode)
                        }.getOrDefault(0)
                        micSamples = read.coerceAtLeast(0)
                    }
                }

                // Discard live PCM while paused so buffers stay fresh and PTS stays synced with MediaRecorder.pause()
                if (paused.get()) {
                    drainEncoder(false)
                    if (systemSamples == 0 && micSamples == 0) {
                        Thread.sleep(10L)
                    }
                    continue
                }

                if (systemSamples == 0 && micSamples == 0) {
                    Thread.sleep(5L)
                    drainEncoder(false)
                    continue
                }

                val frameCount = max(systemSamples / OUTPUT_CHANNELS, micSamples)
                    .coerceAtMost(FRAME_SAMPLES)

                mixToStereo(
                    systemBuffer = systemBuffer,
                    systemSamples = systemSamples,
                    micBuffer = micBuffer,
                    micSamples = micSamples,
                    output = outputBuffer,
                    frameCount = frameCount
                )

                val byteCount = frameCount * OUTPUT_CHANNELS * 2
                encodePcm(outputBuffer, byteCount, presentationTimeUs)
                presentationTimeUs += (frameCount * 1_000_000L) / SAMPLE_RATE
            }

            signalEncoderEndOfStream(presentationTimeUs)
            drainEncoder(true)
        } catch (_: InterruptedException) {
            runCatching {
                signalEncoderEndOfStream(presentationTimeUs)
                drainEncoder(true)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Audio capture loop failed", e)
            runCatching {
                signalEncoderEndOfStream(presentationTimeUs)
                drainEncoder(true)
            }
        }
    }

    private fun mixToStereo(
        systemBuffer: ShortArray,
        systemSamples: Int,
        micBuffer: ShortArray,
        micSamples: Int,
        output: ShortArray,
        frameCount: Int
    ) {
        val systemFrames = systemSamples / OUTPUT_CHANNELS
        for (i in 0 until frameCount) {
            val sysL = if (i < systemFrames) systemBuffer[i * 2].toFloat() else 0f
            val sysR = if (i < systemFrames) systemBuffer[i * 2 + 1].toFloat() else 0f
            val mic = if (i < micSamples) micBuffer[i].toFloat() else 0f

            val left: Float
            val right: Float
            when {
                systemCaptureAvailable && microphoneAvailable -> {
                    left = (sysL * 0.72f) + (mic * 0.72f)
                    right = (sysR * 0.72f) + (mic * 0.72f)
                }
                systemCaptureAvailable -> {
                    left = sysL
                    right = sysR
                }
                else -> {
                    left = mic
                    right = mic
                }
            }
            output[i * 2] = clampToShort(left)
            output[i * 2 + 1] = clampToShort(right)
        }
    }

    private fun clampToShort(value: Float): Short =
        min(32767f, max(-32768f, value)).toInt().toShort()

    private fun encodePcm(pcm: ShortArray, byteCount: Int, presentationTimeUs: Long) {
        val codec = encoder ?: return
        var inputIndex: Int
        while (true) {
            inputIndex = codec.dequeueInputBuffer(10_000)
            if (inputIndex >= 0) break
            drainEncoder(false)
            if (!running.get()) return
        }
        val inputBuffer = codec.getInputBuffer(inputIndex) ?: return
        inputBuffer.clear()
        val limit = min(byteCount, inputBuffer.capacity())
        var byteIndex = 0
        while (byteIndex + 1 < limit) {
            val sample = pcm[byteIndex / 2].toInt()
            inputBuffer.put((sample and 0xFF).toByte())
            inputBuffer.put(((sample shr 8) and 0xFF).toByte())
            byteIndex += 2
        }
        codec.queueInputBuffer(inputIndex, 0, byteIndex, presentationTimeUs, 0)
        drainEncoder(false)
    }

    private fun signalEncoderEndOfStream(presentationTimeUs: Long) {
        val codec = encoder ?: return
        repeat(40) {
            val inputIndex = codec.dequeueInputBuffer(10_000)
            if (inputIndex >= 0) {
                codec.queueInputBuffer(
                    inputIndex,
                    0,
                    0,
                    presentationTimeUs,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
                return
            }
            drainEncoder(false)
        }
    }

    private fun drainEncoder(endOfStream: Boolean) {
        val codec = encoder ?: return
        val bufferInfo = MediaCodec.BufferInfo()
        var sawEndOfStream = false
        var tryAgainCount = 0

        while (true) {
            val outputIndex = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000 else 0)
            when {
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || sawEndOfStream || ++tryAgainCount >= 60) break
                }
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStarted) {
                        val currentMuxer = muxer ?: continue
                        audioTrackIndex = currentMuxer.addTrack(codec.outputFormat)
                        currentMuxer.start()
                        muxerStarted = true
                    }
                }
                outputIndex >= 0 -> {
                    val outputBuffer = codec.getOutputBuffer(outputIndex)
                    if (outputBuffer != null) {
                        if (
                            bufferInfo.size > 0 &&
                            muxerStarted &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            muxer?.writeSampleData(audioTrackIndex, outputBuffer, bufferInfo)
                        }
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawEndOfStream = true
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if (sawEndOfStream) break
                }
            }
        }
    }

    private fun releaseAudioRecords() {
        runCatching { systemAudioRecord?.stop() }
        runCatching { micAudioRecord?.stop() }
        runCatching { systemAudioRecord?.release() }
        runCatching { micAudioRecord?.release() }
        systemAudioRecord = null
        micAudioRecord = null
        systemCaptureAvailable = false
        microphoneAvailable = false
    }

    private fun releaseEverything() {
        if (stopped.getAndSet(true)) return
        releaseAudioRecords()
        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        encoder = null
        runCatching {
            if (muxerStarted) muxer?.stop()
        }
        runCatching { muxer?.release() }
        muxer = null
        muxerStarted = false
        audioTrackIndex = -1
    }
}

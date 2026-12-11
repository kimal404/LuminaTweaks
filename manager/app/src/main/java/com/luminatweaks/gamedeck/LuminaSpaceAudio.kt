/*
 * Copyright (C) 2026 kimal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.luminatweaks.gamedeck

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal enum class SpaceMediaSource {
    AUTO,
    LUMINA,
    EXTERNAL
}

internal enum class SpaceSettingsCategory {
    AUDIO,
    DISPLAY,
    PERFORMANCE,
    DECK,
    SYSTEM
}

internal enum class SpaceUiScalePreset(val scale: Float) {
    COMPACT(0.78f),
    NORMAL(0.85f),
    LARGE(0.94f)
}

internal enum class SpaceSfxProfile {
    CONSOLE,
    CRYSTAL,
    TACTILE
}

internal enum class SpaceSfxEvent {
    CLICK,
    PAGE,
    NAV,
    BACK,
    LAUNCH
}

internal data class SpaceControlConfig(
    val soundEffectsEnabled: Boolean = true,
    val soundEffectsVolume: Float = 0.80f,
    val sfxProfile: SpaceSfxProfile = SpaceSfxProfile.CONSOLE,
    val sfxOnClick: Boolean = true,
    val sfxOnPage: Boolean = true,
    val sfxOnNav: Boolean = true,
    val sfxOnBack: Boolean = true,
    val sfxOnLaunch: Boolean = true,
    val showMediaPill: Boolean = true,
    val showMediaSkipButtons: Boolean = true,
    val mediaSource: SpaceMediaSource = SpaceMediaSource.AUTO,
    val backsoundTrackIndex: Int = 0,
    val backsoundVolume: Float = 0.48f,
    val autoPlayBacksound: Boolean = false,
    val autoPauseOnExternal: Boolean = true,
    val customBacksoundUri: String? = null,
    val customBacksoundTitle: String? = null,
    val showStatusPill: Boolean = true,
    val showClock: Boolean = true,
    val showSeconds: Boolean = false,
    val showBattery: Boolean = true,
    val showNetwork: Boolean = true,
    val showVolume: Boolean = false,
    val showDnd: Boolean = false,
    val showBackgroundDecor: Boolean = true,
    val useGameAccentGlow: Boolean = true,
    val showTelemetryStrip: Boolean = true,
    val keepScreenOn: Boolean = true,
    val uiScalePreset: SpaceUiScalePreset = SpaceUiScalePreset.NORMAL
)

internal object SpaceControlPrefs {
    private const val PREF_NAME = "lumina_space_controls"

    fun load(context: Context): SpaceControlConfig {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val source = runCatching {
            SpaceMediaSource.valueOf(sp.getString("media_source", SpaceMediaSource.AUTO.name)!!)
        }.getOrDefault(SpaceMediaSource.AUTO)
        val scalePreset = runCatching {
            SpaceUiScalePreset.valueOf(sp.getString("ui_scale_preset", SpaceUiScalePreset.NORMAL.name)!!)
        }.getOrDefault(SpaceUiScalePreset.NORMAL)
        val sfxProfile = runCatching {
            SpaceSfxProfile.valueOf(sp.getString("sfx_profile", SpaceSfxProfile.CONSOLE.name)!!)
        }.getOrDefault(SpaceSfxProfile.CONSOLE)
        return SpaceControlConfig(
            soundEffectsEnabled = sp.getBoolean("sfx_enabled", true),
            soundEffectsVolume = sp.getFloat("sfx_vol", 0.80f).coerceIn(0f, 1f),
            sfxProfile = sfxProfile,
            sfxOnClick = sp.getBoolean("sfx_on_click", true),
            sfxOnPage = sp.getBoolean("sfx_on_page", true),
            sfxOnNav = sp.getBoolean("sfx_on_nav", true),
            sfxOnBack = sp.getBoolean("sfx_on_back", true),
            sfxOnLaunch = sp.getBoolean("sfx_on_launch", true),
            showMediaPill = sp.getBoolean("show_media_pill", true),
            showMediaSkipButtons = sp.getBoolean("show_media_skip", true),
            mediaSource = source,
            backsoundTrackIndex = sp.getInt("backsound_track", 0)
                .coerceIn(0, LuminaBacksoundTracks.all.lastIndex),
            backsoundVolume = sp.getFloat("backsound_vol", 0.48f).coerceIn(0.05f, 1f),
            autoPlayBacksound = sp.getBoolean("auto_play_backsound", false),
            autoPauseOnExternal = sp.getBoolean("auto_pause_external", true),
            customBacksoundUri = sp.getString("custom_uri", null)?.takeIf { it.isNotBlank() },
            customBacksoundTitle = sp.getString("custom_title", null)?.takeIf { it.isNotBlank() },
            showStatusPill = sp.getBoolean("show_status_pill", true),
            showClock = sp.getBoolean("show_clock", true),
            showSeconds = sp.getBoolean("show_seconds", false),
            showBattery = sp.getBoolean("show_battery", true),
            showNetwork = sp.getBoolean("show_network", true),
            showVolume = sp.getBoolean("show_volume_v2", false),
            showDnd = sp.getBoolean("show_dnd", false),
            showBackgroundDecor = sp.getBoolean("show_bg_decor", true),
            useGameAccentGlow = sp.getBoolean("use_game_accent", true),
            showTelemetryStrip = sp.getBoolean("show_telemetry", true),
            keepScreenOn = sp.getBoolean("keep_screen_on", true),
            uiScalePreset = scalePreset
        )
    }

    fun save(context: Context, config: SpaceControlConfig) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("sfx_enabled", config.soundEffectsEnabled)
            .putFloat("sfx_vol", config.soundEffectsVolume)
            .putString("sfx_profile", config.sfxProfile.name)
            .putBoolean("sfx_on_click", config.sfxOnClick)
            .putBoolean("sfx_on_page", config.sfxOnPage)
            .putBoolean("sfx_on_nav", config.sfxOnNav)
            .putBoolean("sfx_on_back", config.sfxOnBack)
            .putBoolean("sfx_on_launch", config.sfxOnLaunch)
            .putBoolean("show_media_pill", config.showMediaPill)
            .putBoolean("show_media_skip", config.showMediaSkipButtons)
            .putString("media_source", config.mediaSource.name)
            .putInt("backsound_track", config.backsoundTrackIndex)
            .putFloat("backsound_vol", config.backsoundVolume)
            .putBoolean("auto_play_backsound", config.autoPlayBacksound)
            .putBoolean("auto_pause_external", config.autoPauseOnExternal)
            .putString("custom_uri", config.customBacksoundUri)
            .putString("custom_title", config.customBacksoundTitle)
            .putBoolean("show_status_pill", config.showStatusPill)
            .putBoolean("show_clock", config.showClock)
            .putBoolean("show_seconds", config.showSeconds)
            .putBoolean("show_battery", config.showBattery)
            .putBoolean("show_network", config.showNetwork)
            .putBoolean("show_volume_v2", config.showVolume)
            .putBoolean("show_dnd", config.showDnd)
            .putBoolean("show_bg_decor", config.showBackgroundDecor)
            .putBoolean("use_game_accent", config.useGameAccentGlow)
            .putBoolean("show_telemetry", config.showTelemetryStrip)
            .putBoolean("keep_screen_on", config.keepScreenOn)
            .putString("ui_scale_preset", config.uiScalePreset.name)
            .apply()
    }
}

internal data class LuminaBacksoundTrack(
    val title: String,
    val subtitleId: String,
    val subtitleEn: String,
    val chordsHz: List<DoubleArray>,
    val arpHz: DoubleArray,
    val arpPattern: IntArray,
    val chordDurationSec: Double,
    val arpStepSec: Double,
    val bellFmIndex: Double,
    val reverbWet: Double,
    val subPulseHz: Double
)

internal object LuminaBacksoundTracks {
    val all: List<LuminaBacksoundTrack> = listOf(
        LuminaBacksoundTrack(
            title = "Console Horizon",
            subtitleId = "Menu Konsol · Spatial",
            subtitleEn = "Console Menu · Spatial",
            chordsHz = listOf(
                doubleArrayOf(146.83, 220.00, 277.18, 329.63, 369.99),
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 369.99),
                doubleArrayOf(123.47, 185.00, 220.00, 277.18, 293.66),
                doubleArrayOf(110.00, 164.81, 220.00, 246.94, 329.63)
            ),
            arpHz = doubleArrayOf(587.33, 659.25, 739.99, 880.00, 1108.73, 554.37),
            arpPattern = intArrayOf(0, -1, 2, 3, -1, 4, -1, 1, 2, -1, 5, -1),
            chordDurationSec = 6.4,
            arpStepSec = 0.80,
            bellFmIndex = 0.65,
            reverbWet = 0.44,
            subPulseHz = 0.14
        ),
        LuminaBacksoundTrack(
            title = "Neon Lobby",
            subtitleId = "Ruang Konsol · Rhodes",
            subtitleEn = "Console Lounge · Rhodes",
            chordsHz = listOf(
                doubleArrayOf(174.61, 220.00, 261.63, 329.63, 392.00),
                doubleArrayOf(164.81, 196.00, 246.94, 293.66, 392.00),
                doubleArrayOf(146.83, 220.00, 261.63, 329.63, 349.23),
                doubleArrayOf(130.81, 196.00, 246.94, 293.66, 329.63)
            ),
            arpHz = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 987.77, 880.00),
            arpPattern = intArrayOf(0, 2, -1, 3, 1, -1, 4, -1, 2, 5, -1, 3),
            chordDurationSec = 5.4,
            arpStepSec = 0.45,
            bellFmIndex = 0.85,
            reverbWet = 0.36,
            subPulseHz = 0.28
        ),
        LuminaBacksoundTrack(
            title = "Astral Menu",
            subtitleId = "Atmosfer · Kristal",
            subtitleEn = "Atmosphere · Crystal",
            chordsHz = listOf(
                doubleArrayOf(130.81, 196.00, 246.94, 293.66, 369.99),
                doubleArrayOf(98.00, 146.83, 220.00, 246.94, 369.99),
                doubleArrayOf(110.00, 164.81, 220.00, 261.63, 293.66),
                doubleArrayOf(87.31, 174.61, 220.00, 246.94, 329.63)
            ),
            arpHz = doubleArrayOf(659.25, 739.99, 783.99, 987.77, 1174.66, 587.33),
            arpPattern = intArrayOf(0, -1, -1, 3, -1, 1, -1, 4, -1, -1, 2, 5),
            chordDurationSec = 7.2,
            arpStepSec = 0.90,
            bellFmIndex = 0.52,
            reverbWet = 0.50,
            subPulseHz = 0.10
        )
    )
}

internal class LuminaBacksoundEngine(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var synthJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeCustomUri: String? = null

    @Volatile
    private var targetVolume: Float = 0.48f

    @Volatile
    private var currentTrackIndex: Int = 0

    @Volatile
    var isPlaying: Boolean = false
        private set

    fun updateVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        targetVolume = clamped
        runCatching { mediaPlayer?.setVolume(clamped, clamped) }
    }

    fun start(trackIndex: Int, customUri: String?, volume: Float) {
        targetVolume = volume.coerceIn(0f, 1f)
        currentTrackIndex = trackIndex.coerceIn(0, LuminaBacksoundTracks.all.lastIndex)

        if (!customUri.isNullOrBlank()) {
            stopSynthOnly()
            if (activeCustomUri == customUri && mediaPlayer != null) {
                runCatching {
                    mediaPlayer?.setVolume(targetVolume, targetVolume)
                    if (mediaPlayer?.isPlaying != true) {
                        mediaPlayer?.start()
                    }
                }
                isPlaying = true
                return
            }
            stopMediaPlayerOnly()
            val startedCustom = runCatching {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(appContext, Uri.parse(customUri))
                    isLooping = true
                    prepare()
                    setVolume(targetVolume, targetVolume)
                    start()
                }
                mediaPlayer = player
                activeCustomUri = customUri
                true
            }.getOrDefault(false)

            if (startedCustom) {
                isPlaying = true
                return
            }
        }

        stopMediaPlayerOnly()
        startSynth(currentTrackIndex)
        isPlaying = true
    }

    fun switchTrack(trackIndex: Int, customUri: String?, volume: Float) {
        val wasPlaying = isPlaying
        currentTrackIndex = trackIndex.coerceIn(0, LuminaBacksoundTracks.all.lastIndex)
        targetVolume = volume.coerceIn(0f, 1f)
        if (!wasPlaying) return
        stop()
        start(currentTrackIndex, customUri, targetVolume)
    }

    fun stop() {
        isPlaying = false
        stopSynthOnly()
        stopMediaPlayerOnly()
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun stopSynthOnly() {
        synthJob?.cancel()
        synthJob = null
    }

    private fun stopMediaPlayerOnly() {
        activeCustomUri = null
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    private fun startSynth(trackIndex: Int) {
        stopSynthOnly()
        val track = LuminaBacksoundTracks.all[trackIndex.coerceIn(0, LuminaBacksoundTracks.all.lastIndex)]
        synthJob = scope.launch {
            val sampleRate = 32000
            val minBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val audioTrack = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { audioTrack.release() }
                return@launch
            }

            val framesPerChunk = 1024
            val pcm = ShortArray(framesPerChunk * 2)
            val twoPi = 2.0 * PI
            val invSr = 1.0 / sampleRate
            val chords = track.chordsHz
            val voiceCount = chords.first().size
            val chordDur = track.chordDurationSec
            val fadeDur = 2.2
            val arpStepSec = track.arpStepSec
            val arpPattern = track.arpPattern
            val arpHz = track.arpHz

            val phaseL = DoubleArray(voiceCount)
            val phaseR = DoubleArray(voiceCount)
            val phaseNextL = DoubleArray(voiceCount)
            val phaseNextR = DoubleArray(voiceCount)
            var subPhase = 0.0
            var bellPhase = 0.0
            var bellModPhase = 0.0
            var lastArpStep = -1
            var activeBellFreq = arpHz[0]
            var activeBellPan = 0.5
            var bellAgeSec = 10.0

            val revL1 = FloatArray(11813)
            val revR1 = FloatArray(14947)
            val revL2 = FloatArray(5717)
            val revR2 = FloatArray(7297)
            var iL1 = 0
            var iR1 = 0
            var iL2 = 0
            var iR2 = 0
            var dampL1 = 0f
            var dampR1 = 0f
            var dampL2 = 0f
            var dampR2 = 0f

            var padLpL = 0.0
            var padLpR = 0.0
            var airState = 0.0
            var rng = 0x5A17C31DL

            var sampleCount = 0L
            var smoothGain = 0.0

            try {
                audioTrack.play()
                while (isActive) {
                    val goalGain = targetVolume.toDouble()
                    for (i in 0 until framesPerChunk) {
                        val t = sampleCount * invSr
                        sampleCount++

                        smoothGain += (goalGain - smoothGain) * 0.0012

                        val chordPos = t / chordDur
                        val chordIdx = chordPos.toInt() % chords.size
                        val nextIdx = (chordIdx + 1) % chords.size
                        val inChordSec = (chordPos - chordPos.toInt()) * chordDur
                        val blend = if (inChordSec > chordDur - fadeDur) {
                            val u = ((inChordSec - (chordDur - fadeDur)) / fadeDur).coerceIn(0.0, 1.0)
                            0.5 - 0.5 * cos(PI * u)
                        } else {
                            0.0
                        }

                        val curChord = chords[chordIdx]
                        val nextChord = chords[nextIdx]
                        val wCur = 1.0 - blend

                        var padL = 0.0
                        var padR = 0.0
                        for (v in 0 until voiceCount) {
                            val f = curChord[v]
                            val detune = 0.0014 + v * 0.00025
                            phaseL[v] += twoPi * (f * (1.0 - detune)) * invSr
                            phaseR[v] += twoPi * (f * (1.0 + detune)) * invSr
                            if (phaseL[v] > twoPi) phaseL[v] -= twoPi
                            if (phaseR[v] > twoPi) phaseR[v] -= twoPi

                            val voiceWeight = if (v == 0) 0.24 else 0.17
                            val sL = sin(phaseL[v]) + 0.08 * sin(phaseL[v] * 2.0)
                            val sR = sin(phaseR[v]) + 0.08 * sin(phaseR[v] * 2.0)
                            padL += sL * voiceWeight * wCur
                            padR += sR * voiceWeight * wCur

                            if (blend > 0.0001) {
                                val fn = nextChord[v]
                                phaseNextL[v] += twoPi * (fn * (1.0 - detune)) * invSr
                                phaseNextR[v] += twoPi * (fn * (1.0 + detune)) * invSr
                                if (phaseNextL[v] > twoPi) phaseNextL[v] -= twoPi
                                if (phaseNextR[v] > twoPi) phaseNextR[v] -= twoPi
                                val nL = sin(phaseNextL[v]) + 0.08 * sin(phaseNextL[v] * 2.0)
                                val nR = sin(phaseNextR[v]) + 0.08 * sin(phaseNextR[v] * 2.0)
                                padL += nL * voiceWeight * blend
                                padR += nR * voiceWeight * blend
                            }
                        }

                        val lpCoeff = 0.09 + 0.07 * (0.5 + 0.5 * sin(twoPi * t / 11.5))
                        padLpL += lpCoeff * (padL - padLpL)
                        padLpR += lpCoeff * (padR - padLpR)

                        val subFreq = (curChord[0] * wCur + nextChord[0] * blend) * 0.5
                        subPhase += twoPi * subFreq * invSr
                        if (subPhase > twoPi) subPhase -= twoPi
                        val subBreath = 0.78 + 0.22 * sin(twoPi * t * track.subPulseHz)
                        val subVal = sin(subPhase) * 0.24 * subBreath

                        val step = (t / arpStepSec).toInt()
                        if (step != lastArpStep) {
                            lastArpStep = step
                            val noteIdx = arpPattern[step % arpPattern.size]
                            if (noteIdx >= 0) {
                                activeBellFreq = arpHz[noteIdx % arpHz.size]
                                activeBellPan = 0.5 + 0.36 * sin(step * 1.9 + 0.4)
                                bellAgeSec = 0.0
                            }
                        }
                        bellAgeSec += invSr
                        var bellL = 0.0
                        var bellR = 0.0
                        if (bellAgeSec < 3.6) {
                            bellPhase += twoPi * activeBellFreq * invSr
                            bellModPhase += twoPi * (activeBellFreq * 2.0) * invSr
                            if (bellPhase > twoPi) bellPhase -= twoPi
                            if (bellModPhase > twoPi) bellModPhase -= twoPi
                            val attack = (bellAgeSec / 0.018).coerceIn(0.0, 1.0)
                            val decay = exp(-bellAgeSec * 1.65)
                            val fmAmt = track.bellFmIndex * exp(-bellAgeSec * 4.5)
                            val shimmer = 0.14 * sin(bellPhase * 3.0) * exp(-bellAgeSec * 3.2)
                            val bellVal = (sin(bellPhase + fmAmt * sin(bellModPhase)) + shimmer) * attack * decay * 0.20
                            bellL = bellVal * (1.0 - activeBellPan)
                            bellR = bellVal * activeBellPan
                        }

                        rng = (rng * 6364136223846793005L + 1442695040888963407L)
                        val white = (((rng ushr 33).toInt() and 0x7FFF) / 16384.0) - 1.0
                        airState += 0.025 * (white - airState)
                        val airVal = airState * 0.016 * (0.6 + 0.4 * sin(twoPi * t / 14.0))

                        val dryL = padLpL + subVal + bellL * 0.72 + airVal
                        val dryR = padLpR + subVal + bellR * 0.72 - airVal

                        val sendL = (padLpL * 0.38 + bellL * 1.15).toFloat()
                        val sendR = (padLpR * 0.38 + bellR * 1.15).toFloat()

                        val tapL1 = revL1[iL1]
                        val tapR1 = revR1[iR1]
                        val tapL2 = revL2[iL2]
                        val tapR2 = revR2[iR2]

                        dampL1 += 0.24f * (tapL1 - dampL1)
                        dampR1 += 0.24f * (tapR1 - dampR1)
                        dampL2 += 0.30f * (tapL2 - dampL2)
                        dampR2 += 0.30f * (tapR2 - dampR2)

                        revL1[iL1] = sendL + dampR1 * 0.46f + dampL2 * 0.22f
                        revR1[iR1] = sendR + dampL1 * 0.46f + dampR2 * 0.22f
                        revL2[iL2] = sendL * 0.65f - dampR2 * 0.38f
                        revR2[iR2] = sendR * 0.65f - dampL2 * 0.38f

                        iL1 = (iL1 + 1) % revL1.size
                        iR1 = (iR1 + 1) % revR1.size
                        iL2 = (iL2 + 1) % revL2.size
                        iR2 = (iR2 + 1) % revR2.size

                        val wetL = (dampL1 * 0.62 + dampL2 * 0.38) * track.reverbWet
                        val wetR = (dampR1 * 0.62 + dampR2 * 0.38) * track.reverbWet

                        val outL = tanh((dryL + wetL) * 1.15) * smoothGain
                        val outR = tanh((dryR + wetR) * 1.15) * smoothGain

                        pcm[i * 2] = (outL * 23500.0).roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        pcm[i * 2 + 1] = (outR * 23500.0).roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    audioTrack.write(pcm, 0, pcm.size)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { audioTrack.pause() }
                runCatching { audioTrack.flush() }
                runCatching { audioTrack.stop() }
                runCatching { audioTrack.release() }
            }
        }
    }
}

internal class SpaceUiSoundEngine(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundIds = ConcurrentHashMap<String, Int>()
    private val loadedIds = ConcurrentHashMap<Int, Boolean>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
        .apply {
            setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedIds[sampleId] = true
                }
            }
        }

    @Volatile
    private var released: Boolean = false

    init {
        scope.launch {
            runCatching {
                appContext.cacheDir.listFiles()?.forEach { f ->
                    val n = f.name
                    if (n.startsWith("lumina_sfx_v2_") ||
                        n.startsWith("lumina_sfx_v3_") ||
                        n.startsWith("lumina_sfx_v4_") ||
                        n.startsWith("lumina_space_sfx_")
                    ) {
                        f.delete()
                    }
                }
            }
            for (profile in SpaceSfxProfile.entries) {
                for (event in SpaceSfxEvent.entries) {
                    if (released) return@launch
                    runCatching {
                        val wav = ensureEventWav(profile, event)
                        val id = soundPool.load(wav.absolutePath, 1)
                        if (id != 0) {
                            soundIds[keyOf(profile, event)] = id
                        }
                    }
                }
            }
        }
    }

    fun play(event: SpaceSfxEvent, config: SpaceControlConfig, force: Boolean = false) {
        if (released) return
        if (!force) {
            if (!config.soundEffectsEnabled) return
            val eventEnabled = when (event) {
                SpaceSfxEvent.CLICK -> config.sfxOnClick
                SpaceSfxEvent.PAGE -> config.sfxOnPage
                SpaceSfxEvent.NAV -> config.sfxOnNav
                SpaceSfxEvent.BACK -> config.sfxOnBack
                SpaceSfxEvent.LAUNCH -> config.sfxOnLaunch
            }
            if (!eventEnabled) return
        }
        val id = soundIds[keyOf(config.sfxProfile, event)] ?: return
        if (loadedIds[id] != true) return
        val rawVol = if (force) {
            config.soundEffectsVolume.coerceIn(0.35f, 1f)
        } else {
            config.soundEffectsVolume.coerceIn(0f, 1f)
        }
        val curvedVol = rawVol * rawVol * 0.35f + rawVol * 0.65f
        val weight = when (event) {
            SpaceSfxEvent.NAV -> 0.85f
            SpaceSfxEvent.BACK -> 0.92f
            SpaceSfxEvent.CLICK -> 0.96f
            SpaceSfxEvent.PAGE -> 0.98f
            SpaceSfxEvent.LAUNCH -> 1.0f
        }
        val vol = (curvedVol * weight).coerceIn(0f, 1f)
        if (vol > 0.01f) {
            runCatching { soundPool.play(id, vol, vol, 1, 0, 1f) }
        }
    }

    fun release() {
        released = true
        scope.cancel()
        soundIds.clear()
        loadedIds.clear()
        runCatching { soundPool.release() }
    }

    private fun keyOf(profile: SpaceSfxProfile, event: SpaceSfxEvent): String =
        "${profile.name}_${event.name}"

    private fun ensureEventWav(profile: SpaceSfxProfile, event: SpaceSfxEvent): File {
        val file = File(appContext.cacheDir, "lumina_sfx_v5_${profile.name.lowercase()}_${event.name.lowercase()}.wav")
        if (file.exists() && file.length() > 44L) return file

        val sampleRate = 44100
        val invSr = 1.0 / sampleRate.toDouble()
        val twoPi = 2.0 * PI

        val durationMs = when (profile) {
            SpaceSfxProfile.TACTILE -> when (event) {
                SpaceSfxEvent.NAV -> 18
                SpaceSfxEvent.CLICK -> 26
                SpaceSfxEvent.BACK -> 34
                SpaceSfxEvent.PAGE -> 68
                SpaceSfxEvent.LAUNCH -> 140
            }
            SpaceSfxProfile.CRYSTAL -> when (event) {
                SpaceSfxEvent.NAV -> 34
                SpaceSfxEvent.CLICK -> 54
                SpaceSfxEvent.BACK -> 88
                SpaceSfxEvent.PAGE -> 125
                SpaceSfxEvent.LAUNCH -> 250
            }
            SpaceSfxProfile.CONSOLE -> when (event) {
                SpaceSfxEvent.NAV -> 30
                SpaceSfxEvent.CLICK -> 48
                SpaceSfxEvent.BACK -> 84
                SpaceSfxEvent.PAGE -> 120
                SpaceSfxEvent.LAUNCH -> 240
            }
        }

        val sampleCount = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(sampleCount)

        var thumpPhase = 0.0
        var bodyPhase = 0.0
        var knockPhase = 0.0
        var chimePhase1 = 0.0
        var chimePhase2 = 0.0
        var chimePhase3 = 0.0
        var chimePhase4 = 0.0
        var lpNoise = 0.0
        var lpAir = 0.0
        var outLp = 0.0
        var rng = (profile.ordinal.toLong() * 0x517CC1B727220A95L) xor
            (event.ordinal.toLong() * 0x2545F4914F6CDD1DL) xor
            0x123456789ABCDEFL

        val outLpCoeff = when (profile) {
            SpaceSfxProfile.TACTILE -> 0.68
            SpaceSfxProfile.CONSOLE -> 0.50
            SpaceSfxProfile.CRYSTAL -> 0.62
        }

        for (i in 0 until sampleCount) {
            val t = i * invSr

            rng = rng * 6364136223846793005L + 1442695040888963407L
            val white = (((rng ushr 33).toInt() and 0x7FFF) / 16384.0) - 1.0
            lpNoise += 0.34 * (white - lpNoise)
            lpAir += 0.09 * (white - lpAir)

            val raw = when (profile) {
                SpaceSfxProfile.CONSOLE -> when (event) {
                    SpaceSfxEvent.NAV -> {
                        val fThump = 210.0 + 320.0 * exp(-t * 240.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 150.0) * 0.68

                        bodyPhase += twoPi * 820.0 * invSr
                        val wood = sin(bodyPhase) * exp(-t * 240.0) * 0.30

                        val click = lpNoise * exp(-t * 520.0) * 0.32
                        thump + wood + click
                    }

                    SpaceSfxEvent.CLICK -> {
                        val fThump = 185.0 + 290.0 * exp(-t * 180.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 95.0) * 0.76

                        val fBody = 520.0 + 180.0 * exp(-t * 170.0)
                        bodyPhase += twoPi * fBody * invSr
                        val pop = (sin(bodyPhase) + 0.16 * sin(bodyPhase * 2.0)) * exp(-t * 120.0) * 0.40

                        val click = lpNoise * exp(-t * 460.0) * 0.28
                        thump + pop + click
                    }

                    SpaceSfxEvent.BACK -> {
                        val fThump = 165.0 + 220.0 * exp(-t * 120.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 62.0) * 0.68

                        val fDesc = 349.23 + 174.0 * exp(-t * 58.0)
                        bodyPhase += twoPi * fDesc * invSr
                        val softTone = sin(bodyPhase) * (t / 0.003).coerceIn(0.0, 1.0) * exp(-t * 50.0) * 0.42

                        val dampTap = lpNoise * exp(-t * 420.0) * 0.20
                        thump + softTone + dampTap
                    }

                    SpaceSfxEvent.PAGE -> {
                        val fThump = 180.0 + 220.0 * exp(-t * 155.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 88.0) * 0.54

                        val airEnv = (t / 0.010).coerceIn(0.0, 1.0) * exp(-t * 44.0)
                        val air = lpAir * airEnv * 0.24

                        chimePhase1 += twoPi * 440.0 * invSr
                        chimePhase2 += twoPi * 659.25 * invSr
                        val e1 = (t / 0.003).coerceIn(0.0, 1.0) * exp(-t * 34.0)
                        val t2 = (t - 0.024).coerceAtLeast(0.0)
                        val e2 = if (t >= 0.024) (t2 / 0.003).coerceIn(0.0, 1.0) * exp(-t2 * 30.0) else 0.0
                        val chord = sin(chimePhase1) * e1 * 0.40 +
                            (sin(chimePhase2) + 0.12 * sin(chimePhase2 * 2.0)) * e2 * 0.44
                        thump + air + chord
                    }

                    SpaceSfxEvent.LAUNCH -> {
                        val fSub = 120.0 + 210.0 * exp(-t * 95.0)
                        thumpPhase += twoPi * fSub * invSr
                        val sub = sin(thumpPhase) * exp(-t * 28.0) * 0.66

                        val click = lpNoise * exp(-t * 420.0) * 0.24

                        chimePhase1 += twoPi * 329.63 * invSr
                        chimePhase2 += twoPi * 440.0 * invSr
                        chimePhase3 += twoPi * 554.37 * invSr
                        chimePhase4 += twoPi * 659.25 * invSr

                        val e1 = (t / 0.006).coerceIn(0.0, 1.0) * exp(-t * 14.0)
                        val t2 = (t - 0.018).coerceAtLeast(0.0)
                        val e2 = if (t >= 0.018) (t2 / 0.006).coerceIn(0.0, 1.0) * exp(-t2 * 14.5) else 0.0
                        val t3 = (t - 0.036).coerceAtLeast(0.0)
                        val e3 = if (t >= 0.036) (t3 / 0.007).coerceIn(0.0, 1.0) * exp(-t3 * 15.0) else 0.0
                        val t4 = (t - 0.056).coerceAtLeast(0.0)
                        val e4 = if (t >= 0.056) (t4 / 0.007).coerceIn(0.0, 1.0) * exp(-t4 * 15.0) else 0.0

                        val bloom = sin(chimePhase1) * e1 * 0.30 +
                            sin(chimePhase2) * e2 * 0.28 +
                            sin(chimePhase3) * e3 * 0.26 +
                            (sin(chimePhase4) + 0.10 * sin(chimePhase4 * 2.0)) * e4 * 0.28
                        sub + click + bloom
                    }
                }

                SpaceSfxProfile.CRYSTAL -> when (event) {
                    SpaceSfxEvent.NAV -> {
                        val fThump = 240.0 + 240.0 * exp(-t * 240.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 170.0) * 0.42

                        bodyPhase += twoPi * 1046.5 * invSr
                        val drop = (sin(bodyPhase) + 0.16 * sin(bodyPhase * 2.756)) * exp(-t * 155.0) * 0.52
                        thump + drop
                    }

                    SpaceSfxEvent.CLICK -> {
                        val fThump = 210.0 + 240.0 * exp(-t * 185.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 115.0) * 0.48

                        val fDrop = 880.0 + 260.0 * exp(-t * 140.0)
                        bodyPhase += twoPi * fDrop * invSr
                        val glass = (sin(bodyPhase) + 0.18 * sin(bodyPhase * 2.756)) * exp(-t * 95.0) * 0.54
                        thump + glass
                    }

                    SpaceSfxEvent.BACK -> {
                        val fThump = 185.0 + 180.0 * exp(-t * 130.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 78.0) * 0.42

                        chimePhase1 += twoPi * 783.99 * invSr
                        chimePhase2 += twoPi * 587.33 * invSr
                        val e1 = (t / 0.003).coerceIn(0.0, 1.0) * exp(-t * 62.0)
                        val t2 = (t - 0.022).coerceAtLeast(0.0)
                        val e2 = if (t >= 0.022) (t2 / 0.003).coerceIn(0.0, 1.0) * exp(-t2 * 44.0) else 0.0
                        thump + sin(chimePhase1) * e1 * 0.40 + sin(chimePhase2) * e2 * 0.46
                    }

                    SpaceSfxEvent.PAGE -> {
                        val fThump = 200.0 + 190.0 * exp(-t * 155.0)
                        thumpPhase += twoPi * fThump * invSr
                        val thump = sin(thumpPhase) * exp(-t * 100.0) * 0.38

                        chimePhase1 += twoPi * 659.25 * invSr
                        chimePhase2 += twoPi * 987.77 * invSr
                        val e1 = (t / 0.003).coerceIn(0.0, 1.0) * exp(-t * 32.0)
                        val t2 = (t - 0.024).coerceAtLeast(0.0)
                        val e2 = if (t >= 0.024) (t2 / 0.004).coerceIn(0.0, 1.0) * exp(-t2 * 26.0) else 0.0
                        val s1 = (sin(chimePhase1) + 0.12 * sin(chimePhase1 * 2.756)) * e1 * 0.40
                        val s2 = (sin(chimePhase2) + 0.14 * sin(chimePhase2 * 2.756)) * e2 * 0.44
                        thump + s1 + s2
                    }

                    SpaceSfxEvent.LAUNCH -> {
                        val fSub = 140.0 + 180.0 * exp(-t * 95.0)
                        thumpPhase += twoPi * fSub * invSr
                        val sub = sin(thumpPhase) * exp(-t * 32.0) * 0.48

                        chimePhase1 += twoPi * 523.25 * invSr
                        chimePhase2 += twoPi * 659.25 * invSr
                        chimePhase3 += twoPi * 783.99 * invSr
                        chimePhase4 += twoPi * 1046.5 * invSr
                        val e1 = (t / 0.005).coerceIn(0.0, 1.0) * exp(-t * 14.0)
                        val t2 = (t - 0.020).coerceAtLeast(0.0)
                        val e2 = if (t >= 0.020) (t2 / 0.005).coerceIn(0.0, 1.0) * exp(-t2 * 14.5) else 0.0
                        val t3 = (t - 0.040).coerceAtLeast(0.0)
                        val e3 = if (t >= 0.040) (t3 / 0.005).coerceIn(0.0, 1.0) * exp(-t3 * 15.0) else 0.0
                        val t4 = (t - 0.062).coerceAtLeast(0.0)
                        val e4 = if (t >= 0.062) (t4 / 0.006).coerceIn(0.0, 1.0) * exp(-t4 * 14.0) else 0.0
                        val chime = sin(chimePhase1) * e1 * 0.28 +
                            sin(chimePhase2) * e2 * 0.26 +
                            sin(chimePhase3) * e3 * 0.26 +
                            (sin(chimePhase4) + 0.14 * sin(chimePhase4 * 2.756)) * e4 * 0.28
                        sub + chime
                    }
                }

                SpaceSfxProfile.TACTILE -> {
                    fun dampedEnv(time: Double, tau: Double): Double {
                        if (time <= 0.0) return 0.0
                        val x = time / tau
                        return x * exp(1.0 - x)
                    }

                    when (event) {
                        SpaceSfxEvent.NAV -> {
                            // Crisp precision detent tick (no hiss, no pitch sweep)
                            val tip = sin(twoPi * 1420.0 * t) * dampedEnv(t, 0.0011) * 0.34
                            val body = sin(twoPi * 580.0 * t) * dampedEnv(t, 0.0022) * 0.56
                            tip + body
                        }

                        SpaceSfxEvent.CLICK -> {
                            // Clean muted wooden/switch tap
                            val tip = sin(twoPi * 1180.0 * t) * dampedEnv(t, 0.0012) * 0.28
                            val mid = sin(twoPi * 440.0 * t) * dampedEnv(t, 0.0028) * 0.64
                            val low = sin(twoPi * 220.0 * t) * dampedEnv(t, 0.0042) * 0.32
                            tip + mid + low
                        }

                        SpaceSfxEvent.BACK -> {
                            // Grounded muted low-mid tap
                            val upper = sin(twoPi * 640.0 * t) * dampedEnv(t, 0.0016) * 0.18
                            val body = sin(twoPi * 300.0 * t) * dampedEnv(t, 0.0038) * 0.68
                            val low = sin(twoPi * 165.0 * t) * dampedEnv(t, 0.0054) * 0.34
                            upper + body + low
                        }

                        SpaceSfxEvent.PAGE -> {
                            // Clean dual ascending tactile tap ("tik-tok" halus)
                            val a = sin(twoPi * 460.0 * t) * dampedEnv(t, 0.0022) * 0.46 +
                                sin(twoPi * 1080.0 * t) * dampedEnv(t, 0.0010) * 0.18
                            val t2 = t - 0.026
                            val b = if (t2 > 0.0) {
                                sin(twoPi * 620.0 * t2) * dampedEnv(t2, 0.0026) * 0.56 +
                                    sin(twoPi * 1320.0 * t2) * dampedEnv(t2, 0.0011) * 0.20
                            } else {
                                0.0
                            }
                            a + b
                        }

                        SpaceSfxEvent.LAUNCH -> {
                            // Deep damped tap + warm muted wooden fifth confirm
                            val thump = sin(twoPi * 195.0 * t) * dampedEnv(t, 0.0075) * 0.62 +
                                sin(twoPi * 520.0 * t) * dampedEnv(t, 0.0020) * 0.26
                            val t2 = t - 0.032
                            val confirm = if (t2 > 0.0) {
                                sin(twoPi * 392.0 * t2) * dampedEnv(t2, 0.014) * 0.46 +
                                    sin(twoPi * 587.33 * t2) * dampedEnv(t2, 0.016) * 0.34
                            } else {
                                0.0
                            }
                            thump + confirm
                        }
                    }
                }
            }

            outLp += outLpCoeff * (raw - outLp)
            val headFade = (i.toDouble() / (sampleRate * 0.0004)).coerceIn(0.0, 1.0)
            val tailSamples = (sampleRate * 0.003).coerceAtMost(sampleCount * 0.15)
            val tailFade = ((sampleCount - 1 - i).toDouble() / tailSamples).coerceIn(0.0, 1.0)
            val drive = if (profile == SpaceSfxProfile.TACTILE) 1.0 else 1.15
            val peakGain = if (profile == SpaceSfxProfile.TACTILE) 22000.0 else 25500.0
            val finalSample = tanh(outLp * drive) * headFade * tailFade

            pcm[i] = (finalSample * peakGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }.array()

        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        pcm.forEach { body.putShort(it) }

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(body.array())
        }
        return file
    }
}

internal fun resolveAudioDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotEmpty() }
}

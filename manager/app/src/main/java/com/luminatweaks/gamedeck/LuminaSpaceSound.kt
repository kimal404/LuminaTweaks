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
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private const val SOUND_SAMPLE_RATE = 44100
private const val BGM_SAMPLE_RATE = 22050
private const val SOUND_PREFS = "lumina_space_prefs"
private const val KEY_SOUND_ENABLED = "space_sound_enabled"
private const val KEY_THEME_VOLUME = "space_theme_volume"
private const val KEY_AUTO_DUCK_MEDIA = "space_auto_duck_media"

internal enum class SpaceSfx {
    NAV,
    CLICK,
    TOGGLE_ON,
    TOGGLE_OFF,
    PANEL_OPEN,
    PANEL_CLOSE,
    LAUNCH,
    ROCKET_CHARGE,
    ROCKET_WHOOSH
}

internal object SpaceAudioPrefs {
    fun isSoundEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SOUND_ENABLED, true)
    }

    fun setSoundEnabled(context: Context, value: Boolean) {
        context.applicationContext
            .getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SOUND_ENABLED, value)
            .apply()
    }

    fun getThemeVolume(context: Context): Float {
        return context.applicationContext
            .getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_THEME_VOLUME, 0.42f)
            .coerceIn(0f, 1f)
    }

    fun setThemeVolume(context: Context, value: Float) {
        context.applicationContext
            .getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_THEME_VOLUME, value.coerceIn(0f, 1f))
            .apply()
    }

    fun isAutoDuckEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_DUCK_MEDIA, true)
    }

    fun setAutoDuckEnabled(context: Context, value: Boolean) {
        context.applicationContext
            .getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_DUCK_MEDIA, value)
            .apply()
    }
}

internal class LuminaSpaceSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()
    private val tracks = HashMap<SpaceSfx, AudioTrack>(SpaceSfx.entries.size)
    private var bgmTrack: AudioTrack? = null

    @Volatile private var released = false
    @Volatile private var activityPaused = false
    @Volatile private var mediaDucking = false
    @Volatile private var bgmFadeFactor = 0f

    @Volatile
    var enabled: Boolean = SpaceAudioPrefs.isSoundEnabled(appContext)
        private set

    @Volatile
    var themeVolume: Float = SpaceAudioPrefs.getThemeVolume(appContext)
        private set

    @Volatile
    var autoDuckExternalMedia: Boolean = SpaceAudioPrefs.isAutoDuckEnabled(appContext)
        private set

    init {
        executor.execute {
            if (released) return@execute
            tracks[SpaceSfx.NAV] = buildStaticTrack(synthNav(), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.CLICK] = buildStaticTrack(synthClick(), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.TOGGLE_ON] = buildStaticTrack(synthToggle(true), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.TOGGLE_OFF] = buildStaticTrack(synthToggle(false), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.PANEL_OPEN] = buildStaticTrack(synthPanel(true), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.PANEL_CLOSE] = buildStaticTrack(synthPanel(false), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.LAUNCH] = buildStaticTrack(synthLaunch(), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.ROCKET_CHARGE] = buildStaticTrack(synthRocketCharge(), SOUND_SAMPLE_RATE)
            tracks[SpaceSfx.ROCKET_WHOOSH] = buildStaticTrack(synthRocketWhoosh(), SOUND_SAMPLE_RATE)

            val bgmPcm = synthSpaceThemeLoop()
            val track = buildLoopingBgmTrack(bgmPcm, BGM_SAMPLE_RATE)
            bgmTrack = track
            updateBgmPlaybackLocked()
        }
    }

    fun setSoundEnabled(value: Boolean) {
        enabled = value
        SpaceAudioPrefs.setSoundEnabled(appContext, value)
        if (value) {
            play(SpaceSfx.TOGGLE_ON)
        }
    }

    fun setThemeVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        themeVolume = clamped
        SpaceAudioPrefs.setThemeVolume(appContext, clamped)
        executor.execute {
            if (released) return@execute
            updateBgmPlaybackLocked()
        }
    }

    fun setAutoDuckExternalMedia(value: Boolean) {
        autoDuckExternalMedia = value
        SpaceAudioPrefs.setAutoDuckEnabled(appContext, value)
        executor.execute {
            if (released) return@execute
            updateBgmPlaybackLocked()
        }
    }

    fun setBgmFadeFactor(factor: Float) {
        val clamped = factor.coerceIn(0f, 1f)
        if (abs(clamped - bgmFadeFactor) < 0.015f && clamped > 0f && clamped < 1f) {
            return
        }
        bgmFadeFactor = clamped
        executor.execute {
            if (released) return@execute
            updateBgmPlaybackLocked()
        }
    }

    fun setMediaDucking(isExternalMediaPlaying: Boolean) {
        if (mediaDucking == isExternalMediaPlaying) return
        mediaDucking = isExternalMediaPlaying
        executor.execute {
            if (released) return@execute
            updateBgmPlaybackLocked()
        }
    }

    fun setActivityPaused(paused: Boolean) {
        if (activityPaused == paused) return
        activityPaused = paused
        executor.execute {
            if (released) return@execute
            updateBgmPlaybackLocked()
        }
    }

    fun play(sfx: SpaceSfx) {
        if (!enabled || released) return
        executor.execute {
            if (released) return@execute
            val track = tracks[sfx] ?: return@execute
            runCatching {
                if (track.state != AudioTrack.STATE_INITIALIZED) return@runCatching
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            }
        }
    }

    fun release() {
        released = true
        executor.execute {
            bgmTrack?.let { track ->
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                    track.release()
                }
            }
            bgmTrack = null
            tracks.values.forEach { track ->
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop()
                    }
                    track.release()
                }
            }
            tracks.clear()
        }
        executor.shutdown()
    }

    private fun updateBgmPlaybackLocked() {
        val track = bgmTrack ?: return
        if (track.state != AudioTrack.STATE_INITIALIZED) return
        val ducked = mediaDucking && autoDuckExternalMedia
        val effective = (themeVolume * bgmFadeFactor).coerceIn(0f, 1f)
        val shouldPlay = !released && !activityPaused && !ducked && effective > 0.005f
        runCatching {
            if (shouldPlay) {
                val gain = (effective * effective * 0.65f).coerceIn(0.003f, 0.72f)
                track.setVolume(gain)
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    track.play()
                }
            } else {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
            }
        }
    }

    private fun buildStaticTrack(pcm: ShortArray, sampleRate: Int): AudioTrack {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        return track
    }

    private fun buildLoopingBgmTrack(pcm: ShortArray, sampleRate: Int): AudioTrack {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        if (track.state == AudioTrack.STATE_INITIALIZED) {
            track.setLoopPoints(0, pcm.size, -1)
        }
        return track
    }

    private fun synthNav(): ShortArray {
        val dur = 0.034
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SOUND_SAMPLE_RATE
            val f1 = 760.0 + exp(-t * 140.0) * 240.0
            val f2 = f1 * 2.74
            p1 += 2.0 * PI * f1 / SOUND_SAMPLE_RATE
            p2 += 2.0 * PI * f2 / SOUND_SAMPLE_RATE
            val env = exp(-t * 115.0) * (1.0 - exp(-t * 2400.0))
            val overtoneEnv = exp(-t * 210.0)
            val sample = (sin(p1) * 0.74 + sin(p2) * 0.24 * overtoneEnv) * env * 0.24
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthClick(): ShortArray {
        val dur = 0.044
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SOUND_SAMPLE_RATE
            val f1 = 920.0 + exp(-t * 110.0) * 220.0
            val f2 = f1 * 2.0
            p1 += 2.0 * PI * f1 / SOUND_SAMPLE_RATE
            p2 += 2.0 * PI * f2 / SOUND_SAMPLE_RATE
            val env = exp(-t * 88.0) * (1.0 - exp(-t * 2600.0))
            val sample = (sin(p1) * 0.78 + sin(p2) * 0.20) * env * 0.23
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthToggle(on: Boolean): ShortArray {
        val dur = 0.108
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        val f1 = if (on) 587.33 else 783.99
        val f2 = if (on) 880.0 else 523.25
        val split = (count * 0.38).toInt()
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SOUND_SAMPLE_RATE
            val freq = if (i < split) f1 else f2
            p1 += 2.0 * PI * freq / SOUND_SAMPLE_RATE
            p2 += 2.0 * PI * (freq * 2.0) / SOUND_SAMPLE_RATE
            val localT = if (i < split) t else (i - split).toDouble() / SOUND_SAMPLE_RATE
            val env = exp(-localT * 34.0) * (1.0 - exp(-localT * 1800.0))
            val sample = (sin(p1) * 0.78 + sin(p2) * 0.16 * exp(-localT * 75.0)) * env * 0.24
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthPanel(open: Boolean): ShortArray {
        val dur = 0.068
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        var subPhase = 0.0
        for (i in 0 until count) {
            val p = i.toDouble() / count
            val smooth = 0.5 - 0.5 * cos(p * PI)
            val freq = if (open) 380.0 + smooth * 195.0 else 540.0 - smooth * 185.0
            phase += 2.0 * PI * freq / SOUND_SAMPLE_RATE
            subPhase += 2.0 * PI * (freq * 0.5) / SOUND_SAMPLE_RATE
            val env = sin(p * PI) * sin(p * PI)
            val sample = (sin(phase) * 0.76 + sin(subPhase) * 0.22) * env * 0.15
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthLaunch(): ShortArray {
        val dur = 0.26
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val p = i.toDouble() / count
            val f1 = 260.0 + p * p * 620.0
            val f2 = f1 * 1.5
            p1 += 2.0 * PI * f1 / SOUND_SAMPLE_RATE
            p2 += 2.0 * PI * f2 / SOUND_SAMPLE_RATE
            val attack = (p / 0.12).coerceAtMost(1.0)
            val release = ((1.0 - p) / 0.28).coerceAtMost(1.0)
            val env = attack * release
            val sample = (sin(p1) * 0.65 + sin(p2) * 0.30) * env * 0.30
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthRocketCharge(): ShortArray {
        val dur = 0.92
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        val rng = Random(40411)
        var lp = 0.0
        var pHum = 0.0
        var pHarm = 0.0

        for (i in 0 until count) {
            val p = i.toDouble() / count
            val white = rng.nextDouble() * 2.0 - 1.0
            val alpha = 0.012 + p * p * 0.045
            lp += alpha * (white - lp)

            val fHum = 82.0 + p * p * 128.0
            val fHarm = fHum * 2.0
            pHum += 2.0 * PI * fHum / SOUND_SAMPLE_RATE
            pHarm += 2.0 * PI * fHarm / SOUND_SAMPLE_RATE

            val attack = (p / 0.25).coerceAtMost(1.0)
            val tail = ((1.0 - p) / 0.10).coerceAtMost(1.0)
            val env = attack * tail * (0.35 + 0.65 * p)

            val hum = sin(pHum) * 0.42 + sin(pHarm) * 0.18
            val air = lp * 0.55
            out[i] = toPcm((hum + air) * env * 0.22)
        }
        return out
    }

    private fun synthRocketWhoosh(): ShortArray {
        val dur = 0.96
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        val rng = Random(40496)
        var lp1 = 0.0
        var lp2 = 0.0
        var subPhase = 0.0
        var shimmerPhase = 0.0
        var fifthPhase = 0.0

        for (i in 0 until count) {
            val p = i.toDouble() / count
            val white = rng.nextDouble() * 2.0 - 1.0
            val cutoffAlpha = (0.018 + p * p * 0.28).coerceIn(0.015, 0.34)
            lp1 += cutoffAlpha * (white - lp1)
            lp2 += (cutoffAlpha * 0.85) * (lp1 - lp2)

            val subFreq = 58.0 + p * p * 82.0
            val shimmerFreq = 240.0 + p * p * 540.0
            subPhase += 2.0 * PI * subFreq / SOUND_SAMPLE_RATE
            shimmerPhase += 2.0 * PI * shimmerFreq / SOUND_SAMPLE_RATE
            fifthPhase += 2.0 * PI * (shimmerFreq * 1.498) / SOUND_SAMPLE_RATE

            val attack = (p / 0.14).coerceAtMost(1.0)
            val tail = ((1.0 - p) / 0.34).coerceAtMost(1.0)
            val env = attack * tail * tail

            val whooshAir = lp2 * (1.25 + p * 0.9)
            val subThrust = sin(subPhase) * 0.36 * (1.0 - p * 0.45)
            val cosmicRise = (sin(shimmerPhase) * 0.16 + sin(fifthPhase) * 0.10) * p

            val mixed = (whooshAir * 0.56 + subThrust + cosmicRise) * env * 0.44
            out[i] = toPcm(mixed)
        }
        return out
    }

    private fun synthSpaceThemeLoop(): ShortArray {
        val durSec = 12.0
        val count = (BGM_SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(count)
        val chords = arrayOf(
            doubleArrayOf(174.61, 220.00, 261.63, 329.63),
            doubleArrayOf(164.81, 196.00, 246.94, 293.66),
            doubleArrayOf(146.83, 220.00, 261.63, 329.63),
            doubleArrayOf(130.81, 196.00, 246.94, 329.63)
        )
        val bellNotes = doubleArrayOf(
            523.25, 659.25, 587.33, 440.00,
            493.88, 659.25, 523.25, 392.00
        )
        val chordDur = durSec / chords.size
        val noteDur = durSec / bellNotes.size

        for (i in 0 until count) {
            val t = i.toDouble() / BGM_SAMPLE_RATE
            val chordIdx = ((t / chordDur).toInt()).coerceIn(0, chords.lastIndex)
            val nextIdx = (chordIdx + 1) % chords.size
            val localChord = (t - chordIdx * chordDur) / chordDur
            val blend = if (localChord > 0.72) {
                val x = (localChord - 0.72) / 0.28
                0.5 - 0.5 * cos(x * PI)
            } else {
                0.0
            }

            var pad = 0.0
            val curChord = chords[chordIdx]
            val nxtChord = chords[nextIdx]
            for (n in 0 until 4) {
                val fA = curChord[n]
                val fB = nxtChord[n]
                val wA = (sin(2.0 * PI * fA * t) + 0.42 * sin(2.0 * PI * (fA * 1.003) * t) + 0.16 * sin(2.0 * PI * (fA * 0.5) * t)) / 1.58
                val wB = (sin(2.0 * PI * fB * t) + 0.42 * sin(2.0 * PI * (fB * 1.003) * t) + 0.16 * sin(2.0 * PI * (fB * 0.5) * t)) / 1.58
                pad += (wA * (1.0 - blend) + wB * blend) * 0.22
            }

            val breathe = 0.80 + 0.20 * sin(2.0 * PI * (t / 6.0))
            val noteIdx = ((t / noteDur).toInt()).coerceIn(0, bellNotes.lastIndex)
            val noteT = t - noteIdx * noteDur
            val bellFreq = bellNotes[noteIdx]
            val bellEnv = exp(-noteT * 2.2) * (1.0 - exp(-noteT * 26.0))
            val bell = (sin(2.0 * PI * bellFreq * t) * 0.75 + sin(2.0 * PI * (bellFreq * 2.0) * t) * 0.15) * bellEnv * 0.14

            val loopFade = when {
                t < 0.15 -> t / 0.15
                t > durSec - 0.15 -> (durSec - t) / 0.15
                else -> 1.0
            }.coerceIn(0.0, 1.0)

            val sample = (pad * breathe + bell) * (0.85 + 0.15 * loopFade) * 0.34
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun toPcm(value: Double): Short {
        return (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
    }
}

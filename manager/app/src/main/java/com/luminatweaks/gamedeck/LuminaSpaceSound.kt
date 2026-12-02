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
import kotlin.math.exp
import kotlin.math.sin

private const val SOUND_SAMPLE_RATE = 44100
private const val SOUND_PREFS = "lumina_space_prefs"
private const val KEY_SOUND_ENABLED = "space_sound_enabled"

internal enum class SpaceSfx {
    NAV,
    TOGGLE_ON,
    TOGGLE_OFF,
    PANEL_OPEN,
    PANEL_CLOSE,
    LAUNCH
}

internal class LuminaSpaceSoundEngine(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(SOUND_PREFS, Context.MODE_PRIVATE)
    private val executor = Executors.newSingleThreadExecutor()
    private val tracks = HashMap<SpaceSfx, AudioTrack>(SpaceSfx.entries.size)
    @Volatile private var released = false

    @Volatile
    var enabled: Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        private set

    init {
        executor.execute {
            if (released) return@execute
            tracks[SpaceSfx.NAV] = buildTrack(synthNav())
            tracks[SpaceSfx.TOGGLE_ON] = buildTrack(synthToggle(true))
            tracks[SpaceSfx.TOGGLE_OFF] = buildTrack(synthToggle(false))
            tracks[SpaceSfx.PANEL_OPEN] = buildTrack(synthPanel(true))
            tracks[SpaceSfx.PANEL_CLOSE] = buildTrack(synthPanel(false))
            tracks[SpaceSfx.LAUNCH] = buildTrack(synthLaunch())
        }
    }

    fun setSoundEnabled(value: Boolean) {
        enabled = value
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()
        if (value) {
            play(SpaceSfx.TOGGLE_ON)
        }
    }

    fun play(sfx: SpaceSfx) {
        if (!enabled || released) return
        executor.execute {
            if (released) return@execute
            val track = tracks[sfx] ?: return@execute
            runCatching {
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

    private fun buildTrack(pcm: ShortArray): AudioTrack {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SOUND_SAMPLE_RATE)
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

    private fun synthNav(): ShortArray {
        val count = (SOUND_SAMPLE_RATE * 0.038).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SOUND_SAMPLE_RATE
            val freq = 720.0 + (1.0 - t / 0.038) * 180.0
            phase += 2.0 * PI * freq / SOUND_SAMPLE_RATE
            val env = exp(-t * 95.0) * (1.0 - exp(-t * 1400.0))
            val sample = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.22) * env * 0.34
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthToggle(on: Boolean): ShortArray {
        val dur = 0.145
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        val f1 = if (on) 520.0 else 660.0
        val f2 = if (on) 780.0 else 420.0
        val split = (count * 0.42).toInt()
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SOUND_SAMPLE_RATE
            val freq = if (i < split) f1 else f2
            phase += 2.0 * PI * freq / SOUND_SAMPLE_RATE
            val localT = if (i < split) t else (i - split).toDouble() / SOUND_SAMPLE_RATE
            val env = exp(-localT * 26.0) * (1.0 - exp(-localT * 1100.0))
            val sample = (sin(phase) * 0.78 + sin(phase * 2.0) * 0.16) * env * 0.36
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthPanel(open: Boolean): ShortArray {
        val dur = 0.115
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toDouble() / count
            val freq = if (open) 340.0 + p * 310.0 else 610.0 - p * 270.0
            phase += 2.0 * PI * freq / SOUND_SAMPLE_RATE
            val env = sin(p * PI) * 0.88
            val sample = (sin(phase) * 0.8 + sin(phase * 1.5) * 0.18) * env * 0.28
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun synthLaunch(): ShortArray {
        val dur = 0.28
        val count = (SOUND_SAMPLE_RATE * dur).toInt()
        val out = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until count) {
            val p = i.toDouble() / count
            val f1 = 220.0 + p * p * 640.0
            val f2 = f1 * 1.5
            p1 += 2.0 * PI * f1 / SOUND_SAMPLE_RATE
            p2 += 2.0 * PI * f2 / SOUND_SAMPLE_RATE
            val attack = (p / 0.12).coerceAtMost(1.0)
            val release = ((1.0 - p) / 0.25).coerceAtMost(1.0)
            val env = attack * release
            val sample = (sin(p1) * 0.65 + sin(p2) * 0.30) * env * 0.38
            out[i] = toPcm(sample)
        }
        return out
    }

    private fun toPcm(value: Double): Short {
        return (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
    }
}

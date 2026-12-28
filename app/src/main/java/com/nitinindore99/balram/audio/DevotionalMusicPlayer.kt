package com.nitinindore99.balram.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.nitinindore99.balram.config.RamjiAppConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * On-device synthesizer for a serene 16+ second devotional flute & temple chime dance track
 * (Raga Bhupali pentatonic melody + gentle rhythmic manjira sparkle) so the 15+ second
 * devotional dance ("नाचो" / double-tap) works 100% offline with tiny footprint.
 */
class DevotionalMusicPlayer {

    companion object {
        const val OFFLINE_BHAJAN_LYRICS =
            "रघुपति राघव राजा राम, पतित पावन सीता राम। " +
                "सुंदर विग्रह मेघश्याम, गंगा तुलसी शालिग्राम। " +
                "भज मन प्यारे सीताराम, जय रघुनंदन जय सियाराम। " +
                "मंगल भवन अमंगल हारी, द्रवहु सुदसरथ अजिर बिहारी। " +
                "बोलो सियावर रामचंद्र की जय!"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var playJob: Job? = null
    private var activeTrack: AudioTrack? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _musicEnergy = MutableStateFlow(0f)
    val musicEnergy: StateFlow<Float> = _musicEnergy.asStateFlow()

    fun startDevotionalDanceMusic(
        musicEnabled: Boolean,
        durationMs: Long = RamjiAppConfig.DEVOTIONAL_DANCE_MIN_DURATION_MS,
        duckForVocals: Boolean = false,
        onComplete: () -> Unit = {},
    ) {
        stop()
        _isPlaying.value = true

        playJob = scope.launch {
            val energyUpdater = launch {
                var phase = 0f
                while (isActive) {
                    val pulse = 0.25f + 0.38f * abs(sin(phase * 3.1f))
                    _musicEnergy.value = if (musicEnabled) pulse else 0.15f
                    phase += 0.12f
                    delay(50L)
                }
            }

            try {
                if (musicEnabled) {
                    playSynthesizedTrack(durationMs = durationMs, duckForVocals = duckForVocals)
                } else {
                    delay(durationMs)
                }
            } finally {
                energyUpdater.cancel()
                _musicEnergy.value = 0f
                _isPlaying.value = false
                onComplete()
            }
        }
    }

    private suspend fun playSynthesizedTrack(
        durationMs: Long,
        duckForVocals: Boolean,
    ) = withContext(Dispatchers.IO) {
        val sampleRate = 22050
        val totalSamples = ((sampleRate * durationMs) / 1000L).toInt().coerceAtLeast(sampleRate)
        val pcm = ShortArray(totalSamples)

        // Authentic traditional notation of "Raghupati Raghav Raja Ram, Patit Pavan Sita Ram"
        // (Bilawal/Kafi thaat swaras in C4 octave: Pa=392, Dha=440, Ni=493.88, Sa'=523.25, Komal Ni=466.16, Ma=349.23, Ga=329.63, Re=293.66, Sa=261.63)
        // Ra-ghu-pa-ti Ra-ghav Ra-ja Ram | Pa-tit Pa-van Si-ta Ram
        val raghupatiNotesHz = floatArrayOf(
            392.00f, 392.00f, 440.00f, 440.00f, 392.00f, 349.23f, 329.63f, 329.63f,
            349.23f, 392.00f, 440.00f, 392.00f, 349.23f, 329.63f, 293.66f, 293.66f,
            293.66f, 329.63f, 349.23f, 392.00f, 440.00f, 392.00f, 349.23f, 329.63f,
            293.66f, 329.63f, 293.66f, 261.63f, 261.63f, 261.63f, 261.63f, 261.63f,
        )
        val beatSamples = (sampleRate * 0.38f).toInt().coerceAtLeast(1) // Gentle slow devotional tempo (~79 BPM quarter)
        val tanpuraRootHz = 130.81f // Warm low C3 Sa drone
        val tanpuraPanchamHz = 196.00f // Warm G3 Pa drone
        val masterGain = if (duckForVocals) 0.22 else 0.42

        for (i in 0 until totalSamples) {
            val sec = i.toFloat() / sampleRate
            val beatIdx = i / beatSamples
            val noteIdx = beatIdx % raghupatiNotesHz.size
            val beatT = (i % beatSamples).toFloat() / sampleRate
            val noteFreq = raghupatiNotesHz[noteIdx]
            val taalStep = beatIdx % 8

            // Smooth mellow bansuri flute envelope (soft attack, warm body, no sharp harsh overtones)
            val noteEnv = (1f - exp(-beatT * 14.0).toFloat()) * exp(-beatT * 1.4).toFloat()
            val vibrato = 1.0 + 0.0035 * sin(2.0 * PI * 4.8 * sec)
            val bansuri = (sin(2.0 * PI * noteFreq * vibrato * sec) * 0.80 +
                sin(2.0 * PI * (noteFreq * 2.0) * sec) * 0.12) * noteEnv

            // Soft low-thump dholak bass (only subtle warm drum heartbeat, no shrill clicks/beeps)
            val dholakBass = if (taalStep == 0 || taalStep == 3 || taalStep == 6) {
                val bassPitch = 96.0 - 18.0 * beatT
                sin(2.0 * PI * bassPitch * sec) * exp(-beatT * 12.0).toFloat() * 0.24
            } else {
                0.0
            }

            // Soft warm low tanpura temple drone
            val tanpura = sin(2.0 * PI * tanpuraRootHz * sec) * 0.10 +
                sin(2.0 * PI * tanpuraPanchamHz * sec) * 0.06

            val globalFadeIn = (sec / 0.40f).coerceIn(0f, 1f)
            val remainingSec = (totalSamples - 1 - i).toFloat() / sampleRate
            val globalFadeOut = (remainingSec / 0.50f).coerceIn(0f, 1f)

            val sample = (bansuri * 0.42 + dholakBass + tanpura) * masterGain * globalFadeIn * globalFadeOut
            pcm[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        activeTrack = track
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val waitedStep = 100L
            var elapsed = 0L
            while (elapsed < durationMs && isActive) {
                delay(waitedStep)
                elapsed += waitedStep
            }
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            if (activeTrack === track) {
                activeTrack = null
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        activeTrack?.let { tr ->
            runCatching { tr.stop() }
            runCatching { tr.release() }
        }
        activeTrack = null
        _musicEnergy.value = 0f
        _isPlaying.value = false
    }

    fun release() {
        stop()
        scope.cancel()
    }
}

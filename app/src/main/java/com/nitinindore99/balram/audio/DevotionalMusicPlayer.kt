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
                    playSynthesizedTrack(durationMs)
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

    private suspend fun playSynthesizedTrack(durationMs: Long) = withContext(Dispatchers.IO) {
        val sampleRate = 22050
        val totalSamples = ((sampleRate * durationMs) / 1000L).toInt().coerceAtLeast(sampleRate)
        val pcm = ShortArray(totalSamples)

        // Raga Bhupali celebratory motif: Sa Re Ga Pa Dha Sa' (C5 D5 E5 G5 A5 C6)
        val motifHz = floatArrayOf(
            523.25f, 587.33f, 659.25f, 783.99f,
            880.00f, 783.99f, 659.25f, 587.33f,
            659.25f, 783.99f, 880.00f, 1046.50f,
            880.00f, 783.99f, 659.25f, 523.25f,
        )
        val beatSamples = (sampleRate * 0.42f).toInt()
        val droneHz = 261.63f // Soft Sa tanpura warmth

        for (i in 0 until totalSamples) {
            val sec = i.toFloat() / sampleRate
            val noteIdx = (i / beatSamples) % motifHz.size
            val noteLocalT = (i % beatSamples).toFloat() / sampleRate
            val noteFreq = motifHz[noteIdx]

            // Soft bamboo flute timbre (fundamental + gentle 2nd harmonic)
            val noteEnv = (1f - exp(-noteLocalT * 18.0).toFloat()) * exp(-noteLocalT * 2.8).toFloat()
            val vibrato = 1.0 + 0.006 * sin(2.0 * PI * 5.2 * sec)
            val flute = (sin(2.0 * PI * noteFreq * vibrato * sec) * 0.72 +
                sin(2.0 * PI * (noteFreq * 2.0) * sec) * 0.14) * noteEnv

            // Temple manjira chime shimmer on every 2nd beat
            val manjira = if (noteIdx % 2 == 0) {
                val chimeEnv = exp(-noteLocalT * 14.0).toFloat()
                (sin(2.0 * PI * 2093.0 * sec) * 0.08 + sin(2.0 * PI * 3136.0 * sec) * 0.04) * chimeEnv
            } else {
                0.0
            }

            // Gentle overall fade-in/out over 0.4s at boundaries
            val globalFadeIn = (sec / 0.4f).coerceIn(0f, 1f)
            val remainingSec = (totalSamples - 1 - i).toFloat() / sampleRate
            val globalFadeOut = (remainingSec / 0.45f).coerceIn(0f, 1f)

            val drone = sin(2.0 * PI * droneHz * sec) * 0.09
            val sample = (flute * 0.34 + drone + manjira) * globalFadeIn * globalFadeOut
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

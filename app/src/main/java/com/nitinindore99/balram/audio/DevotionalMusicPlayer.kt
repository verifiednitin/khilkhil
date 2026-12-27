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

        // Joyful Indian Bhajan devotional melody (Raga Yaman/Bilawal insp.: Ma Pa Dha Ni Sa' Dha Pa Ga Ma Pa Ga Re Sa)
        // Notes in Hz: C5=523.25, D5=587.33, E5=659.25, F5=698.46, G5=783.99, A5=880.00, B5=987.77, C6=1046.50
        val bhajanMelodyHz = floatArrayOf(
            523.25f, 587.33f, 659.25f, 659.25f,
            698.46f, 659.25f, 587.33f, 659.25f,
            783.99f, 880.00f, 783.99f, 698.46f,
            659.25f, 587.33f, 523.25f, 523.25f,
            783.99f, 880.00f, 987.77f, 1046.50f,
            987.77f, 880.00f, 783.99f, 698.46f,
            659.25f, 783.99f, 659.25f, 587.33f,
            523.25f, 587.33f, 523.25f, 523.25f,
        )
        val beatSamples = (sampleRate * 0.34f).toInt().coerceAtLeast(1) // ~176 eighth-beats/min Kaharwa Bhajan taal
        val tanpuraRootHz = 261.63f // C4 Sa
        val tanpuraPanchamHz = 392.00f // G4 Pa

        for (i in 0 until totalSamples) {
            val sec = i.toFloat() / sampleRate
            val beatIdx = i / beatSamples
            val noteIdx = beatIdx % bhajanMelodyHz.size
            val beatT = (i % beatSamples).toFloat() / sampleRate
            val noteFreq = bhajanMelodyHz[noteIdx]
            val taalStep = beatIdx % 8 // 8-beat Kaharwa Bhajan Theka (Dha Ge Na Ti Na Ka Dhin Na)

            // Rich bansuri + soft harmonium bhajan voice
            val noteEnv = (1f - exp(-beatT * 22.0).toFloat()) * exp(-beatT * 2.1).toFloat()
            val vibrato = 1.0 + 0.005 * sin(2.0 * PI * 5.4 * sec)
            val bansuri = (sin(2.0 * PI * noteFreq * vibrato * sec) * 0.68 +
                sin(2.0 * PI * (noteFreq * 2.0) * sec) * 0.16 +
                sin(2.0 * PI * (noteFreq * 3.0) * sec) * 0.05) * noteEnv

            // Warm Dholak / Tabla bayan bass boom ("Dha / Ge / Dhin") + sharp dayan chaanti ("Na / Ti")
            val tablaBayan = if (taalStep == 0 || taalStep == 1 || taalStep == 6) {
                val bassPitch = if (taalStep == 6) 118.0 - 24.0 * beatT else 98.0 - 20.0 * beatT
                sin(2.0 * PI * bassPitch * sec) * exp(-beatT * 14.0).toFloat() * 0.28
            } else {
                0.0
            }
            val tablaDayan = if (taalStep == 0 || taalStep == 2 || taalStep == 4 || taalStep == 6) {
                sin(2.0 * PI * 392.0 * sec) * exp(-beatT * 24.0).toFloat() * 0.16
            } else {
                0.0
            }

            // Crisp temple manjira (brass cymbals) on every beat, brighter on main taal accents
            val manjiraGain = if (taalStep % 2 == 0) 0.11 else 0.05
            val manjira = (sin(2.0 * PI * 2093.0 * sec) * 0.65 + sin(2.0 * PI * 3136.0 * sec) * 0.35) *
                exp(-beatT * 17.0).toFloat() * manjiraGain

            // Soft Sa-Pa tanpura temple ambience
            val tanpura = sin(2.0 * PI * tanpuraRootHz * sec) * 0.07 +
                sin(2.0 * PI * tanpuraPanchamHz * sec) * 0.04

            val globalFadeIn = (sec / 0.35f).coerceIn(0f, 1f)
            val remainingSec = (totalSamples - 1 - i).toFloat() / sampleRate
            val globalFadeOut = (remainingSec / 0.45f).coerceIn(0f, 1f)

            val sample = (bansuri * 0.32 + tablaBayan + tablaDayan + manjira + tanpura) * globalFadeIn * globalFadeOut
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

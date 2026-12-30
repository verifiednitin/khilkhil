package com.nitinindore99.balram.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.nitinindore99.balram.config.RamjiAppConfig
import com.nitinindore99.balram.rust.RustCoreBridge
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
import kotlin.math.abs
import kotlin.math.sin

/**
 * Plays rotating devotional bansuri + tanpura Bhajan tracks synthesized in native Rust
 * (`0 = रघुपति राघव`, `1 = अच्युतम केशवम`, `2 = मंगल भवन अमंगल हारी`).
 */
class DevotionalMusicPlayer {

    companion object {
        val BHAJAN_LYRICS_LIST = listOf(
            "रघुपति राघव राजा राम, पतित पावन सीता राम। सुंदर विग्रह मेघश्याम, गंगा तुलसी शालिग्राम। बोलो सियावर रामचंद्र की जय!",
            "अच्युतम केशवम कृष्ण दामोदरम, राम नारायणम जानकी वल्लभम। बोलो प्यारे श्री राम की जय!",
            "मंगल भवन अमंगल हारी, द्रवहु सुदसरथ अजिर बिहारी। राम सिया राम सिया राम जय जय राम!",
        )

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
    private var bhajanCursor: Int = 0

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _musicEnergy = MutableStateFlow(0f)
    val musicEnergy: StateFlow<Float> = _musicEnergy.asStateFlow()

    fun nextBhajanIndex(): Int {
        val idx = bhajanCursor % BHAJAN_LYRICS_LIST.size
        bhajanCursor += 1
        return idx
    }

    fun startDevotionalDanceMusic(
        musicEnabled: Boolean,
        durationMs: Long = RamjiAppConfig.DEVOTIONAL_DANCE_MIN_DURATION_MS,
        duckForVocals: Boolean = true,
        bhajanId: Int = 0,
        onComplete: () -> Unit = {},
    ) {
        stop()
        _isPlaying.value = true

        playJob = scope.launch {
            val energyUpdater = launch {
                var phase = 0f
                while (isActive) {
                    val pulse = 0.28f + 0.40f * abs(sin(phase * 3.1f))
                    _musicEnergy.value = if (musicEnabled) pulse else 0.18f
                    phase += 0.12f
                    delay(50L)
                }
            }

            try {
                if (musicEnabled) {
                    playRustBhajanTrack(
                        durationMs = durationMs,
                        bhajanId = bhajanId,
                        duckForVocals = duckForVocals,
                    )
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

    private suspend fun playRustBhajanTrack(
        durationMs: Long,
        bhajanId: Int,
        duckForVocals: Boolean,
    ) = withContext(Dispatchers.IO) {
        val sampleRate = 24000
        val pcm = if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeSynthesizeBhajan(
                sampleRate = sampleRate,
                durationMs = durationMs.toInt(),
                bhajanId = bhajanId,
                duckForVocals = duckForVocals,
            )
        } else {
            ShortArray((sampleRate * (durationMs / 1000L).coerceAtLeast(1L)).toInt())
        }
        if (pcm.isEmpty()) return@withContext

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
            val step = 100L
            var elapsed = 0L
            while (elapsed < durationMs && isActive) {
                delay(step)
                elapsed += step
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

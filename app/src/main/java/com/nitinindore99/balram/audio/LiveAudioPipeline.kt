package com.nitinindore99.balram.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import com.nitinindore99.balram.rust.RustCoreBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Echo protection window backed natively by Rust (`ramji_core::audio_dsp::PlaybackEchoWindow`).
 * Falls back cleanly to atomic timestamps when running without native libs.
 */
internal class PlaybackEchoWindow {
    @Volatile
    private var queuedAudioEndMs = 0L

    @Volatile
    private var echoGuardUntilMs = 0L

    fun recordAudioChunk(durationMs: Long, tailGuardMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeEchoRecordChunk(durationMs, tailGuardMs, nowMs)
            return
        }
        val dur = durationMs.coerceAtLeast(20L)
        val newEnd = maxOf(nowMs, queuedAudioEndMs) + dur
        queuedAudioEndMs = newEnd
        echoGuardUntilMs = maxOf(echoGuardUntilMs, newEnd + tailGuardMs.coerceAtLeast(0L))
    }

    fun markExternalGuard(durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeEchoMarkExternal(durationMs, nowMs)
            return
        }
        val until = nowMs + durationMs.coerceAtLeast(180L)
        echoGuardUntilMs = maxOf(echoGuardUntilMs, until)
    }

    fun isAudioPlaying(nowMs: Long = System.currentTimeMillis()): Boolean {
        return if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeEchoIsPlaying(nowMs)
        } else {
            nowMs < queuedAudioEndMs
        }
    }

    fun isBusy(nowMs: Long = System.currentTimeMillis()): Boolean {
        return if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeEchoIsBusy(nowMs)
        } else {
            nowMs < maxOf(queuedAudioEndMs, echoGuardUntilMs)
        }
    }

    fun reset() {
        if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeEchoReset()
        }
        queuedAudioEndMs = 0L
        echoGuardUntilMs = 0L
    }
}

/**
 * Full-duplex audio pipeline whose PCM DSP, noise-gating, echo window, playback clarity boost,
 * and chimes run natively in Rust while Android AudioRecord/AudioTrack handles hardware I/O.
 */
class LiveAudioPipeline {
    companion object {
        const val INPUT_SAMPLE_RATE = 16000
        const val OUTPUT_SAMPLE_RATE = 24000
        private const val SPEAKER_GAIN_BOOST = 1.24f
        private const val MIC_NOISE_GATE = 0.025f
    }

    @Volatile
    private var isCapturing = false
    private var recorder: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var player: AudioTrack? = null
    private val playerLock = Any()

    internal val echoWindow = PlaybackEchoWindow()

    fun startPlayback() {
        synchronized(playerLock) {
            if (player != null) return
            val minBuf = AudioTrack.getMinBufferSize(
                OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(3840)

            player = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build().apply {
                    play()
                }
        }
    }

    fun playPcm24k(pcmBytes: ByteArray): Float {
        if (pcmBytes.isEmpty()) return 0f
        val durationMs = (pcmBytes.size / 48L).coerceAtLeast(20L)
        val tailGuardMs = if (echoCanceler?.enabled == true) 220L else 320L
        echoWindow.recordAudioChunk(durationMs = durationMs, tailGuardMs = tailGuardMs)

        val enhanced = if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeEnhancePlaybackPcm24k(pcmBytes, SPEAKER_GAIN_BOOST)
        } else {
            pcmBytes
        }

        synchronized(playerLock) {
            if (player == null) startPlayback()
            player?.write(enhanced, 0, enhanced.size)
        }

        return if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeComputePcm16Rms(enhanced)
        } else {
            0.3f
        }
    }

    fun markExternalPlayback(durationMs: Long) {
        echoWindow.markExternalGuard(durationMs)
    }

    fun isAudioPlaying(): Boolean = echoWindow.isAudioPlaying()

    fun isSpeakerBusy(): Boolean = echoWindow.isBusy()

    fun flushPlayback() {
        echoWindow.reset()
        synchronized(playerLock) {
            runCatching {
                player?.pause()
                player?.flush()
                player?.play()
            }
        }
    }

    fun stopPlayback() {
        echoWindow.reset()
        synchronized(playerLock) {
            runCatching {
                player?.pause()
                player?.flush()
                player?.stop()
                player?.release()
            }
            player = null
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun captureMicLoop(
        onAudioChunk: (ByteArray, Float) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2560)

        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )
        recorder = rec
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        val chunk = ByteArray(1920) // 60ms @ 16kHz mono PCM16
        isCapturing = true
        try {
            rec.startRecording()
            while (isCapturing) {
                val read = rec.read(chunk, 0, chunk.size)
                if (read > 0) {
                    val raw = chunk.copyOf(read)
                    val conditioned = if (RustCoreBridge.isNativeLoaded) {
                        RustCoreBridge.nativeConditionMicPcm16(raw, MIC_NOISE_GATE)
                    } else {
                        raw
                    }
                    val rms = if (RustCoreBridge.isNativeLoaded) {
                        RustCoreBridge.nativeComputePcm16Rms(conditioned)
                    } else {
                        0.15f
                    }
                    onAudioChunk(conditioned, rms)
                }
            }
        } finally {
            isCapturing = false
            runCatching { echoCanceler?.release() }
            echoCanceler = null
            runCatching { rec.stop() }
            runCatching { rec.release() }
            recorder = null
        }
    }

    fun stopCapture() {
        isCapturing = false
    }

    /** Plays a Rust-synthesized devotional chime (`kind`: 0=joyful, 1=star reward, 2=calm). */
    suspend fun playJoyfulChime(kind: Int = 0) = withContext(Dispatchers.IO) {
        val sr = 24000
        val pcm = if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeSynthesizeChime(sr, kind)
        } else {
            ShortArray(sr / 3)
        }
        if (pcm.isEmpty()) return@withContext

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(((pcm.size * 1000L) / sr).coerceIn(250L, 900L))
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }
}

package com.nitinindore99.balram.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full-duplex audio helper for Gemini Live:
 * - Captures 16 kHz mono 16-bit PCM with AcousticEchoCanceler when available
 * - Plays 24 kHz mono 16-bit PCM chunks with live RMS lip-sync amplitude
 * - Supports instant flush on barge-in (interrupted)
 */
internal class PlaybackEchoWindow {
    @Volatile
    private var queuedAudioEndMs = 0L

    @Volatile
    private var echoGuardUntilMs = 0L

    fun recordAudioChunk(durationMs: Long, tailGuardMs: Long, nowMs: Long = System.currentTimeMillis()) {
        val dur = durationMs.coerceAtLeast(20L)
        val newEnd = maxOf(nowMs, queuedAudioEndMs) + dur
        queuedAudioEndMs = newEnd
        echoGuardUntilMs = maxOf(echoGuardUntilMs, newEnd + tailGuardMs.coerceAtLeast(0L))
    }

    fun markExternalGuard(durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
        val until = nowMs + durationMs.coerceAtLeast(180L)
        echoGuardUntilMs = maxOf(echoGuardUntilMs, until)
    }

    fun isAudioPlaying(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < queuedAudioEndMs

    fun isBusy(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < maxOf(queuedAudioEndMs, echoGuardUntilMs)

    fun reset() {
        queuedAudioEndMs = 0L
        echoGuardUntilMs = 0L
    }
}

class LiveAudioPipeline {
    companion object {
        const val INPUT_SAMPLE_RATE = 16000
        const val OUTPUT_SAMPLE_RATE = 24000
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
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3840)

            player = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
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
        // 24 kHz mono 16-bit PCM = 48,000 bytes/sec = 48 bytes/ms
        val durationMs = (pcmBytes.size / 48L).coerceAtLeast(20L)
        val tailGuardMs = if (echoCanceler?.enabled == true) 180L else 320L
        echoWindow.recordAudioChunk(durationMs = durationMs, tailGuardMs = tailGuardMs)
        synchronized(playerLock) {
            if (player == null) startPlayback()
            player?.write(pcmBytes, 0, pcmBytes.size)
        }
        return computePcm16Rms(pcmBytes)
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
        onAudioChunk: (ByteArray, Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2560)

        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        recorder = rec
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        val chunk = ByteArray(1920) // 60 ms at 16 kHz mono 16-bit for crisp low-latency VAD
        isCapturing = true
        try {
            rec.startRecording()
            while (isCapturing) {
                val read = rec.read(chunk, 0, chunk.size)
                if (read > 0) {
                    val copy = chunk.copyOf(read)
                    onAudioChunk(copy, computePcm16Rms(copy))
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

    private fun computePcm16Rms(bytes: ByteArray): Float {
        if (bytes.size < 2) return 0f
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = bytes.size / 2
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = bb.getShort(i * 2) / 32768.0
            sumSq += s * s
        }
        return (sqrt(sumSq / count).toFloat() * 4.5f).coerceIn(0f, 1f)
    }

    /**
     * Playful chime / giggle sound for offline Talking-Ram interactions.
     */
    suspend fun playJoyfulChime() = withContext(Dispatchers.IO) {
        val sr = 22050
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        val noteSamples = sr / 11
        val pcm = ShortArray(notes.size * noteSamples)
        for (n in notes.indices) {
            val f = notes[n]
            val off = n * noteSamples
            for (i in 0 until noteSamples) {
                val t = i.toFloat() / sr
                val env = exp(-t * 11.0).toFloat() * (1f - exp(-t * 150.0).toFloat())
                pcm[off + i] = (sin(2.0 * PI * f * t) * env * 0.34 * 32767.0)
                    .toInt()
                    .coerceIn(-32767, 32767)
                    .toShort()
            }
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(380)
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }
}

package com.nitinindore99.khilkhil.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Records 0.5 s of background noise followed by 4.0 s of 16 kHz mono PCM audio,
 * emitting live normalized loudness [0f..1f] so the egg shakes in real time.
 * Also handles private WAV storage, playback with energy envelope, and egg giggle chimes.
 */
object LaughRecorder {
    private const val SAMPLE_RATE = AudioFeatureExtractor.SAMPLE_RATE
    private const val NOISE_SAMPLES = SAMPLE_RATE / 2      // 0.5 s
    private const val RECORD_SAMPLES = SAMPLE_RATE * 4     // 4.0 s

    enum class CapturePhase { NOISE, RECORDING }

    data class RecordingResult(
        val noiseFloorRms: Float,
        val samples: ShortArray,
        val savedWavFile: File?
    )

    @SuppressLint("MissingPermission")
    suspend fun recordLaugh(
        context: Context,
        creatureId: String,
        onPhaseChange: (CapturePhase) -> Unit,
        onProgress: (Float) -> Unit,
        onLiveEnergy: (Float) -> Unit
    ): RecordingResult = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        val noiseBuf = ShortArray(NOISE_SAMPLES)
        val mainBuf = ShortArray(RECORD_SAMPLES)

        try {
            recorder.startRecording()

            // Phase 1: 0.5 s background noise floor
            onPhaseChange(CapturePhase.NOISE)
            onProgress(0f)
            readExact(recorder, noiseBuf) { _, frac ->
                onProgress(frac * 0.12f)
            }
            val noiseFloor = AudioFeatureExtractor.measureNoiseFloorRms(noiseBuf)

            // Phase 2: 4.0 s laugh capture
            onPhaseChange(CapturePhase.RECORDING)
            readExact(recorder, mainBuf) { chunkRms, frac ->
                val norm = AudioFeatureExtractor.normalizeRmsAgainstNoise(chunkRms, noiseFloor)
                onLiveEnergy(norm)
                onProgress(0.12f + frac * 0.88f)
            }
            onLiveEnergy(0f)

            val wavFile = saveWavToPrivateStorage(context, creatureId, mainBuf)
            RecordingResult(noiseFloor, mainBuf, wavFile)
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }
    }

    private fun readExact(
        recorder: AudioRecord,
        dest: ShortArray,
        onChunk: (Float, Float) -> Unit
    ) {
        var offset = 0
        val chunk = ShortArray(640) // 40 ms
        while (offset < dest.size) {
            val toRead = minOf(chunk.size, dest.size - offset)
            val read = recorder.read(chunk, 0, toRead)
            if (read > 0) {
                System.arraycopy(chunk, 0, dest, offset, read)
                offset += read
                var sumSq = 0.0
                for (i in 0 until read) {
                    val f = chunk[i] / 32768.0
                    sumSq += f * f
                }
                onChunk(sqrt(sumSq / read).toFloat(), offset.toFloat() / dest.size)
            } else {
                break
            }
        }
    }

    fun saveWavToPrivateStorage(context: Context, id: String, samples: ShortArray): File {
        val dir = File(context.filesDir, "laughs").apply { mkdirs() }
        val file = File(dir, "$id.wav")
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }.array()

        FileOutputStream(file).use { fos ->
            fos.write(header)
            val bb = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) bb.putShort(s)
            fos.write(bb.array())
        }
        return file
    }

    fun loadWavFromFile(file: File): ShortArray {
        if (!file.exists()) return ShortArray(0)
        return FileInputStream(file).use { AudioFeatureExtractor.readWavAs16kMono(it) }
    }

    suspend fun playLaughWithEnergy(
        file: File,
        onEnergy: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        val samples = loadWavFromFile(file)
        if (samples.isEmpty()) return@withContext

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val frameSamples = SAMPLE_RATE / 20 // 50 ms chunks
            var pos = 0
            while (pos < samples.size) {
                val end = minOf(samples.size, pos + frameSamples)
                var sumSq = 0.0
                for (i in pos until end) {
                    val f = samples[i] / 32768.0
                    sumSq += f * f
                }
                val rms = sqrt(sumSq / (end - pos)).toFloat()
                onEnergy((rms * 4.5f).coerceIn(0f, 1f))
                Thread.sleep(50)
                pos = end
            }
            onEnergy(0f)
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }

    suspend fun playEggGiggleChime() = withContext(Dispatchers.IO) {
        val sr = 22050
        val notes = floatArrayOf(523.25f, 659.25f, 587.33f, 783.99f)
        val noteSamples = sr / 10 // 100 ms each
        val pcm = ShortArray(notes.size * noteSamples)
        for (n in notes.indices) {
            val f = notes[n]
            val off = n * noteSamples
            for (i in 0 until noteSamples) {
                val t = i.toFloat() / sr
                val env = exp(-t * 12.0).toFloat() * (1f - exp(-t * 140.0).toFloat())
                pcm[off + i] = (sin(2.0 * PI * f * t) * env * 0.35 * 32767.0)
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
            Thread.sleep(420)
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }
}

package com.nitinindore99.khilkhil.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Records 0.5 s of background noise followed by 4.0 s of 16 kHz mono PCM audio,
 * emitting live loudness [0f..1f] so the egg shakes in real time.
 */
object LaughRecorder {
    private const val SAMPLE_RATE = AudioFeatureExtractor.SAMPLE_RATE
    private const val NOISE_SAMPLES = SAMPLE_RATE / 2      // 0.5 s
    private const val RECORD_SAMPLES = SAMPLE_RATE * 4     // 4.0 s

    data class RecordingResult(
        val noiseFloorRms: Float,
        val samples: ShortArray,
        val savedWavFile: File?
    )

    @SuppressLint("MissingPermission")
    suspend fun recordLaugh(
        context: Context,
        creatureId: String,
        onPhaseChange: (String) -> Unit,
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

            // Phase 1: 0.5 s noise floor
            onPhaseChange("Measuring room noise...")
            readExact(recorder, noiseBuf) { /* keep egg still */ }
            val noiseFloor = AudioFeatureExtractor.measureNoiseFloorRms(noiseBuf)

            // Phase 2: 4.0 s laugh capture
            onPhaseChange("Laugh now!")
            readExact(recorder, mainBuf) { chunkRms ->
                val norm = ((chunkRms - noiseFloor) / (noiseFloor * 10f).coerceAtLeast(0.12f))
                    .coerceIn(0f, 1f)
                onLiveEnergy(norm)
            }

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
        onChunkRms: (Float) -> Unit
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
                onChunkRms(sqrt(sumSq / read).toFloat())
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
            putInt(16) // PCM
            putShort(1) // Mono-channel? 1 = PCM
            putShort(1) // channels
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
}

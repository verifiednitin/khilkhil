package com.nitinindore99.khilkhil.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.nitinindore99.khilkhil.model.CreatureDna
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Deterministic pentatonic song synthesizer using AudioTrack.
 * Same DNA = same song: notes follow the 16-point contour,
 * tempo follows burstsPerSec.
 */
object CreatureSongPlayer {
    const val DEFAULT_SAMPLE_RATE = 22050

    // C major pentatonic across 2 octaves
    private val PENTATONIC_HZ = floatArrayOf(
        261.63f, 293.66f, 329.63f, 392.00f, 440.00f,
        523.25f, 587.33f, 659.25f, 783.99f, 880.00f
    )

    fun synthesizeSongPcm(
        dna: CreatureDna,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): Pair<ShortArray, Int> {
        val stepMs = (1000f / (dna.features.burstsPerSec.coerceIn(1.5f, 8f) * 1.5f))
            .toInt()
            .coerceIn(100, 360)
        val samplesPerNote = (sampleRate * stepMs) / 1000
        val totalSamples = samplesPerNote * dna.contour.size
        val pcm = ShortArray(totalSamples)
        val pitchShift = if (dna.isRare) 1.25f else 1.0f

        for (i in dna.contour.indices) {
            val c = dna.contour[i].coerceIn(0f, 1f)
            val noteIdx = (c * (PENTATONIC_HZ.size - 1)).toInt()
            val freq = PENTATONIC_HZ[noteIdx] * pitchShift
            val offset = i * samplesPerNote

            for (s in 0 until samplesPerNote) {
                val t = s.toFloat() / sampleRate
                val env = exp(-t * 8.5).toFloat() * (1f - exp(-t * 140.0).toFloat())
                val wave = sin(2.0 * PI * freq * t).toFloat() +
                    0.28f * sin(4.0 * PI * freq * t).toFloat() +
                    0.12f * sin(6.0 * PI * freq * t).toFloat()
                pcm[offset + s] = (wave * env * 0.42f * 32767f)
                    .toInt()
                    .coerceIn(-32767, 32767)
                    .toShort()
            }
        }
        return pcm to stepMs
    }

    suspend fun playSong(dna: CreatureDna, onNoteBeat: (Float) -> Unit = {}) =
        withContext(Dispatchers.IO) {
            val (pcm, stepMs) = synthesizeSongPcm(dna, DEFAULT_SAMPLE_RATE)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(DEFAULT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                for (i in dna.contour.indices) {
                    onNoteBeat(dna.contour[i].coerceIn(0.25f, 1f))
                    Thread.sleep(stepMs.toLong())
                }
                onNoteBeat(0f)
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
            }
        }
}

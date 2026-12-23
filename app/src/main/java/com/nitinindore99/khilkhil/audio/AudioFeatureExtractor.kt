package com.nitinindore99.khilkhil.audio

import com.nitinindore99.khilkhil.model.AudioFeatures
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.model.LaughType
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Extracts normalized acoustic features from 16 kHz mono PCM audio:
 * - 20 ms frame RMS envelope normalized in dB against the 0.5 s noise floor
 * - Bursts per second
 * - Median pitch & pitch range via YIN (40 ms window, 20 ms hop, 75..900 Hz)
 * - Zero-crossing rate (ZCR)
 * - 16-point pitch/energy contour
 */
object AudioFeatureExtractor {
    const val SAMPLE_RATE = 16000
    private const val FRAME_SIZE = 320 // 20 ms at 16 kHz
    private const val YIN_WINDOW = 640 // 40 ms window for reliable pitch down to 75 Hz
    const val NOISY_ROOM_THRESHOLD = 0.14f

    fun measureNoiseFloorRms(noiseSamples: ShortArray): Float {
        if (noiseSamples.isEmpty()) return 0.01f
        var sumSq = 0.0
        for (s in noiseSamples) {
            val f = s / 32768.0
            sumSq += f * f
        }
        return sqrt(sumSq / noiseSamples.size).toFloat().coerceAtLeast(0.004f)
    }

    fun normalizeRmsAgainstNoise(rawRms: Float, noiseFloorRms: Float): Float {
        if (rawRms <= noiseFloorRms * 1.05f) return 0f
        // Map 0..32 dB above noise floor into 0f..1f so quiet & loud phones behave consistently
        val snrDb = (20.0 * log10((rawRms / noiseFloorRms.coerceAtLeast(0.004f)).toDouble())).toFloat()
        return (snrDb / 32f).coerceIn(0f, 1f)
    }

    fun extract(
        samples: ShortArray,
        noiseFloorRms: Float
    ): Pair<AudioFeatures, FloatArray> {
        if (samples.size < YIN_WINDOW) {
            val defaultFeatures = AudioFeatures(0.15f, 0.3f, 1.5f, 240f, 60f, 0.1f)
            return defaultFeatures to FloatArray(CreatureDna.CONTOUR_SIZE) { 0.4f }
        }

        val numFrames = samples.size / FRAME_SIZE
        val rmsFrames = FloatArray(numFrames)
        val pitchFrames = FloatArray(numFrames)
        var totalZcr = 0f

        for (f in 0 until numFrames) {
            val start = f * FRAME_SIZE
            var sumSq = 0.0
            var zc = 0
            for (i in 0 until FRAME_SIZE) {
                val cur = samples[start + i] / 32768f
                sumSq += cur * cur
                if (i > 0) {
                    val prev = samples[start + i - 1] / 32768f
                    if ((cur >= 0f && prev < 0f) || (cur < 0f && prev >= 0f)) zc++
                }
            }
            val rawRms = sqrt(sumSq / FRAME_SIZE).toFloat()
            val normRms = normalizeRmsAgainstNoise(rawRms, noiseFloorRms)
            rmsFrames[f] = normRms
            totalZcr += zc.toFloat() / FRAME_SIZE

            pitchFrames[f] = if (normRms > 0.10f && start + YIN_WINDOW <= samples.size) {
                estimatePitchYin(samples, start, YIN_WINDOW)
            } else {
                0f
            }
        }

        val rmsMean = rmsFrames.average().toFloat().coerceIn(0f, 1f)
        val rmsPeak = (rmsFrames.maxOrNull() ?: 0f).coerceIn(0f, 1f)
        val avgZcr = (totalZcr / numFrames).coerceIn(0f, 1f)

        // Bursts per second: detect distinct laughter syllables above adaptive threshold
        val threshold = (rmsMean * 1.15f).coerceIn(0.15f, 0.65f)
        var bursts = 0
        var inBurst = false
        var cooldown = 0
        for (rms in rmsFrames) {
            if (cooldown > 0) cooldown--
            if (!inBurst && rms > threshold && cooldown == 0) {
                bursts++
                inBurst = true
                cooldown = 4 // ~80 ms refractory
            } else if (inBurst && rms < threshold * 0.68f) {
                inBurst = false
            }
        }
        val durationSec = (samples.size.toFloat() / SAMPLE_RATE).coerceAtLeast(0.5f)
        val burstsPerSec = (bursts / durationSec).coerceIn(0.25f, 15f)

        val validPitches = pitchFrames.filter { it in 75f..900f }.sorted()
        val medianPitch = if (validPitches.isNotEmpty()) {
            validPitches[validPitches.size / 2]
        } else {
            240f
        }
        val pitchRange = if (validPitches.size >= 4) {
            val p10 = validPitches[(validPitches.size * 0.1f).toInt()]
            val p90 = validPitches[(validPitches.size * 0.9f).toInt()]
            (p90 - p10).coerceIn(0f, 800f)
        } else {
            60f
        }

        // 16-point combined pitch/energy contour
        val contour = FloatArray(CreatureDna.CONTOUR_SIZE) { idx ->
            val fStart = (idx * numFrames) / CreatureDna.CONTOUR_SIZE
            val fEnd = (((idx + 1) * numFrames) / CreatureDna.CONTOUR_SIZE).coerceAtLeast(fStart + 1)
            var eSum = 0f
            var pSum = 0f
            var pCount = 0
            for (f in fStart until fEnd.coerceAtMost(numFrames)) {
                eSum += rmsFrames[f]
                if (pitchFrames[f] > 0f) {
                    pSum += ((pitchFrames[f] - 75f) / 600f).coerceIn(0f, 1f)
                    pCount++
                }
            }
            val eAvg = eSum / (fEnd - fStart)
            val pAvg = if (pCount > 0) pSum / pCount else 0.4f
            (eAvg * 0.55f + pAvg * 0.45f).coerceIn(0.05f, 1f)
        }

        val features = AudioFeatures(
            rmsMean = rmsMean,
            rmsPeak = rmsPeak,
            burstsPerSec = burstsPerSec,
            medianPitchHz = medianPitch,
            pitchRangeHz = pitchRange,
            zcr = avgZcr
        )
        return features to contour
    }

    fun classifyLaughType(features: AudioFeatures, contour: FloatArray): LaughType {
        val rising = contour.takeLast(4).average() - contour.take(4).average()
        return when {
            rising > 0.16 && features.pitchRangeHz >= 80f -> LaughType.ROCKET
            features.burstsPerSec >= 4.8f -> LaughType.FIRECRACKER
            features.rmsPeak >= 0.72f && features.medianPitchHz < 200f -> LaughType.EARTHQUAKE
            features.medianPitchHz >= 370f -> LaughType.BIRDIE
            features.zcr >= 0.25f -> LaughType.WHISTLE
            features.rmsMean < 0.32f -> LaughType.SECRET_GIGGLE
            else -> LaughType.FIRECRACKER
        }
    }

    /**
     * Reads a 16-bit PCM WAV stream into 16 kHz mono ShortArray (resamples linearly if needed)
     * for Debug build emulator testing.
     */
    fun readWavAs16kMono(inputStream: InputStream): ShortArray {
        val bytes = inputStream.readBytes()
        if (bytes.size < 44) return ShortArray(0)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes[0].toInt().toChar() != 'R' || bytes[1].toInt().toChar() != 'I') {
            return ShortArray(0)
        }

        var channels = 1
        var srcRate = SAMPLE_RATE
        var bitsPerSample = 16
        var pos = 12
        var dataStart = -1
        var dataLen = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(pos + 4).coerceAtLeast(0)
            val payloadPos = pos + 8
            if (chunkId == "fmt " && payloadPos + 16 <= bytes.size) {
                channels = bb.getShort(payloadPos + 2).toInt().coerceIn(1, 2)
                srcRate = bb.getInt(payloadPos + 4).coerceIn(8000, 96000)
                bitsPerSample = bb.getShort(payloadPos + 14).toInt()
            } else if (chunkId == "data") {
                dataStart = payloadPos
                dataLen = minOf(chunkSize, bytes.size - payloadPos)
                break
            }
            pos = payloadPos + chunkSize + (chunkSize and 1)
        }

        if (dataStart < 0 || bitsPerSample != 16 || dataLen < 2) return ShortArray(0)
        val frameBytes = channels * 2
        val totalSrcFrames = dataLen / frameBytes
        val monoSrc = ShortArray(totalSrcFrames) { i ->
            val framePos = dataStart + i * frameBytes
            if (channels == 1) {
                bb.getShort(framePos)
            } else {
                val l = bb.getShort(framePos).toInt()
                val r = bb.getShort(framePos + 2).toInt()
                ((l + r) / 2).toShort()
            }
        }

        if (srcRate == SAMPLE_RATE) return monoSrc

        val targetLen = ((totalSrcFrames.toLong() * SAMPLE_RATE) / srcRate).toInt().coerceAtLeast(1)
        return ShortArray(targetLen) { i ->
            val srcPos = i.toFloat() * srcRate / SAMPLE_RATE
            val idx0 = srcPos.toInt().coerceIn(0, monoSrc.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, monoSrc.lastIndex)
            val frac = srcPos - idx0
            (monoSrc[idx0] * (1f - frac) + monoSrc[idx1] * frac).toInt().toShort()
        }
    }

    /**
     * YIN fundamental frequency estimator on a 40 ms window.
     */
    private fun estimatePitchYin(samples: ShortArray, offset: Int, windowSize: Int): Float {
        val half = windowSize / 2
        val minLag = SAMPLE_RATE / 900 // ~17
        val maxLag = (SAMPLE_RATE / 75).coerceAtMost(half - 1) // 213
        if (maxLag <= minLag) return 0f

        val diff = FloatArray(maxLag + 1)
        for (tau in 1..maxLag) {
            var sum = 0f
            for (i in 0 until half) {
                val d = (samples[offset + i] - samples[offset + i + tau]) / 32768f
                sum += d * d
            }
            diff[tau] = sum
        }

        val cmnd = FloatArray(maxLag + 1)
        cmnd[0] = 1f
        var runningSum = 0f
        for (tau in 1..maxLag) {
            runningSum += diff[tau]
            cmnd[tau] = if (runningSum > 0f) diff[tau] * tau / runningSum else 1f
        }

        val threshold = 0.16f
        var bestTau = -1
        for (tau in minLag..maxLag) {
            if (cmnd[tau] < threshold) {
                bestTau = tau
                while (bestTau + 1 <= maxLag && cmnd[bestTau + 1] < cmnd[bestTau]) {
                    bestTau++
                }
                break
            }
        }
        return if (bestTau > 0) SAMPLE_RATE.toFloat() / bestTau else 0f
    }
}

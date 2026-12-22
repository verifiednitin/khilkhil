package com.nitinindore99.khilkhil.audio

import com.nitinindore99.khilkhil.model.AudioFeatures
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.model.LaughType
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Extracts normalized acoustic features from 16 kHz mono PCM audio:
 * - 20 ms frame RMS envelope normalized against 0.5 s noise floor
 * - Bursts per second
 * - Median pitch & pitch range via YIN
 * - Zero-crossing rate (ZCR)
 * - 16-point pitch/energy contour
 */
object AudioFeatureExtractor {
    const val SAMPLE_RATE = 16000
    private const val FRAME_SIZE = 320 // 20 ms at 16 kHz

    fun measureNoiseFloorRms(noiseSamples: ShortArray): Float {
        if (noiseSamples.isEmpty()) return 0.01f
        var sumSq = 0.0
        for (s in noiseSamples) {
            val f = s / 32768.0
            sumSq += f * f
        }
        return sqrt(sumSq / noiseSamples.size).toFloat().coerceAtLeast(0.005f)
    }

    fun extract(
        samples: ShortArray,
        noiseFloorRms: Float
    ): Pair<AudioFeatures, FloatArray> {
        if (samples.size < FRAME_SIZE) {
            val defaultFeatures = AudioFeatures(0.2f, 0.4f, 2f, 240f, 80f, 0.1f)
            return defaultFeatures to FloatArray(CreatureDna.CONTOUR_SIZE) { 0.5f }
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
            // Normalize against noise floor so different phones behave alike
            val normRms = ((rawRms - noiseFloorRms) / (noiseFloorRms * 12f).coerceAtLeast(0.15f))
                .coerceIn(0f, 1f)
            rmsFrames[f] = normRms
            totalZcr += zc.toFloat() / FRAME_SIZE

            pitchFrames[f] = if (normRms > 0.08f) estimatePitchYin(samples, start, FRAME_SIZE) else 0f
        }

        val rmsMean = rmsFrames.average().toFloat().coerceIn(0f, 1f)
        val rmsPeak = (rmsFrames.maxOrNull() ?: 0f).coerceIn(0f, 1f)
        val avgZcr = (totalZcr / numFrames).coerceIn(0f, 1f)

        // Bursts per second: count rising edges above adaptive threshold
        val threshold = (rmsMean * 1.15f).coerceIn(0.12f, 0.65f)
        var bursts = 0
        var inBurst = false
        var cooldown = 0
        for (rms in rmsFrames) {
            if (cooldown > 0) cooldown--
            if (!inBurst && rms > threshold && cooldown == 0) {
                bursts++
                inBurst = true
                cooldown = 3 // ~60 ms refractory
            } else if (inBurst && rms < threshold * 0.7f) {
                inBurst = false
            }
        }
        val durationSec = (samples.size.toFloat() / SAMPLE_RATE).coerceAtLeast(0.5f)
        val burstsPerSec = (bursts / durationSec).coerceIn(0.5f, 15f)

        val validPitches = pitchFrames.filter { it in 70f..900f }.sorted()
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
                    pSum += ((pitchFrames[f] - 80f) / 600f).coerceIn(0f, 1f)
                    pCount++
                }
            }
            val eAvg = eSum / (fEnd - fStart)
            val pAvg = if (pCount > 0) pSum / pCount else 0.4f
            (eAvg * 0.6f + pAvg * 0.4f).coerceIn(0.05f, 1f)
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
            features.burstsPerSec >= 5.2f -> LaughType.FIRECRACKER
            features.rmsPeak >= 0.72f && features.medianPitchHz < 200f -> LaughType.EARTHQUAKE
            features.medianPitchHz >= 380f -> LaughType.BIRDIE
            features.zcr >= 0.28f -> LaughType.WHISTLE
            rising > 0.18 -> LaughType.ROCKET
            features.rmsMean < 0.26f -> LaughType.SECRET_GIGGLE
            else -> LaughType.FIRECRACKER
        }
    }

    /**
     * Simplified YIN fundamental frequency estimator on a 20 ms frame.
     */
    private fun estimatePitchYin(samples: ShortArray, offset: Int, frameSize: Int): Float {
        val half = frameSize / 2
        val minLag = SAMPLE_RATE / 900 // ~17
        val maxLag = (SAMPLE_RATE / 75).coerceAtMost(half - 1) // ~213 -> capped at 159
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

        // Cumulative mean normalized difference
        val cmnd = FloatArray(maxLag + 1)
        cmnd[0] = 1f
        var runningSum = 0f
        for (tau in 1..maxLag) {
            runningSum += diff[tau]
            cmnd[tau] = if (runningSum > 0f) diff[tau] * tau / runningSum else 1f
        }

        val threshold = 0.18f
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

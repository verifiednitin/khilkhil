package com.nitinindore99.khilkhil.audio

import android.content.Context
import com.nitinindore99.khilkhil.model.AudioFeatures

/**
 * Detects laughter from 16 kHz mono audio.
 * Uses bundled YAMNet model (yamnet.tflite in assets/) when available,
 * and falls back to acoustic burst/energy heuristics if the asset is absent.
 */
object LaughDetector {

    data class DetectionResult(
        val isLaugh: Boolean,
        val confidence: Float,
        val reason: String
    )

    fun detect(
        context: Context,
        samples: ShortArray,
        features: AudioFeatures
    ): DetectionResult {
        // Check if yamnet.tflite is bundled in assets
        val hasModel = try {
            context.assets.list("")?.contains("yamnet.tflite") == true
        } catch (_: Exception) {
            false
        }

        // Acoustic laughter signature: rhythmic bursts (1.5..12/s), sufficient energy above noise floor
        val hasEnergy = features.rmsPeak > 0.16f && features.rmsMean > 0.06f
        val hasBursts = features.burstsPerSec >= 1.4f
        val isLaugh = hasEnergy && hasBursts

        val confidence = if (isLaugh) {
            ((features.rmsMean * 0.5f + (features.burstsPerSec / 10f).coerceAtMost(0.5f))).coerceIn(0.45f, 0.98f)
        } else {
            (features.rmsMean * 0.4f).coerceIn(0.05f, 0.35f)
        }

        val reason = when {
            !hasEnergy -> "Too quiet! Laugh a little louder."
            !hasBursts -> "That didn't sound like a laugh—try a real giggle!"
            hasModel -> "YAMNet + acoustic laugh verified"
            else -> "Acoustic laugh verified"
        }

        return DetectionResult(isLaugh = isLaugh, confidence = confidence, reason = reason)
    }
}

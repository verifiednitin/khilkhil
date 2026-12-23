package com.nitinindore99.khilkhil.audio

import android.content.Context
import android.util.Log
import com.nitinindore99.khilkhil.model.AudioFeatures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * On-device laughter detector using the bundled YAMNet model (assets/yamnet.tflite)
 * via Google AI Edge LiteRT (org.tensorflow.lite.Interpreter) + normalized acoustic checks.
 */
object LaughDetector {
    private const val TAG = "LaughDetector"
    private const val YAMNET_ASSET = "yamnet.tflite"
    private const val WINDOW_SAMPLES = 15600 // 0.975 s at 16 kHz
    private const val HOP_SAMPLES = 7800     // 50% overlap

    // Verified indices inside assets/yamnet.tflite embedded yamnet_label_list.txt:
    // 13: Laughter, 14: Baby laughter, 15: Giggle, 16: Snicker, 17: Belly laugh, 18: Chuckle, chortle
    private val LAUGH_CLASS_INDICES = intArrayOf(13, 14, 15, 16, 17, 18)

    enum class RejectReason { NONE, TOO_QUIET, NOT_A_LAUGH, MODEL_ERROR }

    data class DetectionResult(
        val isLaugh: Boolean,
        val confidence: Float,
        val rejectReason: RejectReason
    )

    suspend fun detect(
        context: Context,
        samples: ShortArray,
        features: AudioFeatures
    ): DetectionResult = withContext(Dispatchers.Default) {
        val hasEnergy = features.rmsPeak >= 0.14f && features.rmsMean >= 0.04f
        if (!hasEnergy) {
            return@withContext DetectionResult(
                isLaugh = false,
                confidence = 0f,
                rejectReason = RejectReason.TOO_QUIET
            )
        }

        val hasBursts = features.burstsPerSec >= 1.15f
        val yamnetScores = runYamnetWindows(context, samples)
        if (yamnetScores == null) {
            return@withContext DetectionResult(
                isLaugh = false,
                confidence = 0f,
                rejectReason = RejectReason.MODEL_ERROR
            )
        }

        val maxLaughProb = yamnetScores.maxOrNull() ?: 0f
        val activeLaughWindows = yamnetScores.count { it >= 0.08f }

        val isLaugh = maxLaughProb >= 0.14f ||
            (maxLaughProb >= 0.08f && activeLaughWindows >= 2 && hasBursts)

        DetectionResult(
            isLaugh = isLaugh,
            confidence = maxLaughProb.coerceIn(0f, 1f),
            rejectReason = if (isLaugh) RejectReason.NONE else RejectReason.NOT_A_LAUGH
        )
    }

    private fun loadModelMapped(context: Context): MappedByteBuffer {
        context.assets.openFd(YAMNET_ASSET).use { afd ->
            FileInputStream(afd.fileDescriptor).use { fis ->
                return fis.channel.map(
                    FileChannel.MapMode.READ_ONLY,
                    afd.startOffset,
                    afd.declaredLength
                )
            }
        }
    }

    private fun runYamnetWindows(context: Context, samples: ShortArray): List<Float>? {
        return try {
            val options = Interpreter.Options().apply { setNumThreads(2) }
            Interpreter(loadModelMapped(context), options).use { interpreter ->
                val inShape = interpreter.getInputTensor(0).shape()
                val outShape = interpreter.getOutputTensor(0).shape()
                val numClasses = outShape.lastOrNull() ?: 521
                val inRank2 = inShape.size == 2
                val outRank2 = outShape.size == 2

                val floatWin1D = FloatArray(WINDOW_SAMPLES)
                val floatWin2D = arrayOf(floatWin1D)
                val out1D = FloatArray(numClasses)
                val out2D = arrayOf(out1D)

                val results = mutableListOf<Float>()
                var offset = 0
                while (offset == 0 || offset + WINDOW_SAMPLES <= samples.size) {
                    for (i in 0 until WINDOW_SAMPLES) {
                        val idx = offset + i
                        floatWin1D[i] = if (idx < samples.size) samples[idx] / 32768f else 0f
                    }
                    val inputObj: Any = if (inRank2) floatWin2D else floatWin1D
                    val outputObj: Any = if (outRank2) out2D else out1D
                    interpreter.run(inputObj, outputObj)

                    var laughSum = 0f
                    for (classIdx in LAUGH_CLASS_INDICES) {
                        if (classIdx < out1D.size) {
                            laughSum += out1D[classIdx]
                        }
                    }
                    results.add(laughSum.coerceIn(0f, 1f))
                    if (offset + WINDOW_SAMPLES >= samples.size) break
                    offset += HOP_SAMPLES
                }
                results
            }
        } catch (e: Throwable) {
            Log.e(TAG, "YAMNet LiteRT inference failed", e)
            null
        }
    }
}

package com.nitinindore99.khilkhil.model

import java.security.MessageDigest
import kotlin.random.Random

/**
 * Deterministic, order-independent baby mixing:
 * mix(A, B) == mix(B, A) on both phones!
 */
object CreatureMixer {

    fun mix(a: CreatureDna, b: CreatureDna): CreatureDna {
        val (first, second) = if (a.seed < b.seed || (a.seed == b.seed && a.name <= b.name)) {
            a to b
        } else {
            b to a
        }

        val digest = MessageDigest.getInstance("SHA-256").apply {
            update(first.seed.toString().toByteArray())
            update(second.seed.toString().toByteArray())
            update(first.laughType.ordinal.toByte())
            update(second.laughType.ordinal.toByte())
        }.digest()

        var babySeed = 0L
        for (i in 0 until 8) {
            babySeed = (babySeed shl 8) or (digest[i].toLong() and 0xFFL)
        }
        val rng = Random(babySeed)

        val blendedFeatures = AudioFeatures(
            rmsMean = ((first.features.rmsMean + second.features.rmsMean) * 0.5f).coerceIn(0f, 1f),
            rmsPeak = maxOf(first.features.rmsPeak, second.features.rmsPeak).coerceIn(0f, 1f),
            burstsPerSec = if (rng.nextBoolean()) first.features.burstsPerSec else second.features.burstsPerSec,
            medianPitchHz = ((first.features.medianPitchHz + second.features.medianPitchHz) * 0.5f)
                .coerceIn(75f, 900f),
            pitchRangeHz = ((first.features.pitchRangeHz + second.features.pitchRangeHz) * 0.5f)
                .coerceIn(10f, 800f),
            zcr = ((first.features.zcr + second.features.zcr) * 0.5f).coerceIn(0f, 1f)
        )

        val babyContour = FloatArray(CreatureDna.CONTOUR_SIZE) { i ->
            val pick = if (rng.nextBoolean()) first.contour[i] else second.contour[i]
            val avg = (first.contour[i] + second.contour[i]) * 0.5f
            (pick * 0.5f + avg * 0.5f).coerceIn(0.05f, 1f)
        }

        val babyType = if (rng.nextBoolean()) first.laughType else second.laughType
        val isGoldenMutation = rng.nextFloat() < 0.05f // 5% golden mutation
        val babyName = "${first.name.take(4)}${second.name.takeLast(4)}".ifBlank { "BabyKhil" }

        return CreatureDna(
            seed = babySeed,
            features = blendedFeatures,
            contour = babyContour,
            laughType = babyType,
            generation = maxOf(first.generation, second.generation) + 1,
            name = babyName,
            parentNames = listOf(first.name, second.name),
            isRare = isGoldenMutation
        )
    }
}

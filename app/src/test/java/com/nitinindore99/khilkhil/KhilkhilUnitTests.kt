package com.nitinindore99.khilkhil

import com.nitinindore99.khilkhil.audio.AudioFeatureExtractor
import com.nitinindore99.khilkhil.audio.CreatureSongPlayer
import com.nitinindore99.khilkhil.model.AudioFeatures
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.model.CreatureMixer
import com.nitinindore99.khilkhil.model.LaughType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class KhilkhilUnitTests {

    @Test
    fun dna_qrRoundTrip_and_sizeLimit_includingHindi() {
        val dna = CreatureDna(
            seed = 987654321L,
            features = AudioFeatures(0.35f, 0.85f, 4.2f, 320f, 140f, 0.18f),
            contour = FloatArray(16) { (it / 15f).coerceIn(0.05f, 1f) },
            laughType = LaughType.BIRDIE,
            generation = 2,
            name = "खिलखिल बेबी बहुत प्यारा नाम",
            parentNames = listOf("लड्डू", "मिश्री"),
            isRare = true
        )
        val qr = dna.toQrString()
        assertTrue("QR text must be under 300 chars, was ${qr.length}", qr.length < 300)
        assertTrue(qr.startsWith("KK1:"))

        val decoded = CreatureDna.fromQrString(qr)
        assertNotNull(decoded)
        assertEquals(dna.seed, decoded!!.seed)
        assertEquals(dna.laughType, decoded.laughType)
        assertEquals(dna.generation, decoded.generation)
        assertEquals(dna.parentNames, decoded.parentNames)
        assertEquals(dna.isRare, decoded.isRare)
        assertEquals(16, decoded.contour.size)
    }

    @Test
    fun dna_badQr_rejected() {
        assertNull(CreatureDna.fromQrString(""))
        assertNull(CreatureDna.fromQrString("INVALID:123"))
        assertNull(CreatureDna.fromQrString("KK1:corrupted_base64_data"))

        val valid = CreatureDna.randomForPreview(42L).toQrString()
        // Tamper last char -> CRC32 mismatch must reject
        val tampered = valid.dropLast(1) + if (valid.last() == 'A') 'B' else 'A'
        assertNull(CreatureDna.fromQrString(tampered))
    }

    @Test
    fun mixer_isDeterministicAndOrderIndependent() {
        val a = CreatureDna.randomForPreview(11111L).copy(name = "Alpha", generation = 1)
        val b = CreatureDna.randomForPreview(22222L).copy(name = "Beta", generation = 3)
        val mixAB = CreatureMixer.mix(a, b)
        val mixBA = CreatureMixer.mix(b, a)

        assertEquals(mixAB.seed, mixBA.seed)
        assertEquals(4, mixAB.generation)
        assertEquals(mixAB.generation, mixBA.generation)
        assertEquals(mixAB.laughType, mixBA.laughType)
        assertEquals(mixAB.isRare, mixBA.isRare)
        assertEquals(mixAB.name, mixBA.name)
        assertEquals(mixAB.parentNames, mixBA.parentNames)
        assertArrayEquals(mixAB.contour, mixBA.contour, 0.0001f)
    }

    @Test
    fun audioFeatures_syntheticSineWave_and_normalization() {
        val sr = AudioFeatureExtractor.SAMPLE_RATE
        val freq = 250f
        val samples = ShortArray(sr * 2) { i ->
            (sin(2.0 * PI * freq * i / sr) * 14000.0).toInt().toShort()
        }
        val (features, contour) = AudioFeatureExtractor.extract(samples, 0.01f)
        assertEquals(16, contour.size)
        assertTrue("Expected medianPitchHz near 250Hz, got ${features.medianPitchHz}", features.medianPitchHz in 210f..290f)
        assertTrue("Expected rmsPeak > 0.3, got ${features.rmsPeak}", features.rmsPeak > 0.3f)
    }

    @Test
    fun audioFeatures_syntheticBursts_and_classifications() {
        val sr = AudioFeatureExtractor.SAMPLE_RATE
        // 6 bursts per second -> Firecracker
        val firecrackerSamples = ShortArray(sr * 2) { i ->
            val t = i.toFloat() / sr
            val burstEnv = if (((t * 6f) % 1f) < 0.45f) 1f else 0.02f
            (sin(2.0 * PI * 280.0 * t) * burstEnv * 15000.0).toInt().toShort()
        }
        val (fcFeat, fcContour) = AudioFeatureExtractor.extract(firecrackerSamples, 0.01f)
        assertTrue("Expected >= 4.5 bursts/s, got ${fcFeat.burstsPerSec}", fcFeat.burstsPerSec >= 4.5f)
        assertEquals(LaughType.FIRECRACKER, AudioFeatureExtractor.classifyLaughType(fcFeat, fcContour))

        // Rising pitch -> Rocket
        val risingContour = FloatArray(16) { i -> (0.2f + i * 0.05f).coerceIn(0f, 1f) }
        val rocketFeat = AudioFeatures(0.45f, 0.8f, 3.0f, 240f, 220f, 0.14f)
        assertEquals(LaughType.ROCKET, AudioFeatureExtractor.classifyLaughType(rocketFeat, risingContour))

        // Loud & deep -> Earthquake
        val flatContour = FloatArray(16) { 0.5f }
        val eqFeat = AudioFeatures(0.6f, 0.88f, 3.0f, 140f, 40f, 0.10f)
        assertEquals(LaughType.EARTHQUAKE, AudioFeatureExtractor.classifyLaughType(eqFeat, flatContour))

        // High pitch -> Birdie
        val birdieFeat = AudioFeatures(0.4f, 0.65f, 3.2f, 460f, 80f, 0.15f)
        assertEquals(LaughType.BIRDIE, AudioFeatureExtractor.classifyLaughType(birdieFeat, flatContour))

        // High ZCR -> Whistle
        val whistleFeat = AudioFeatures(0.4f, 0.6f, 2.8f, 260f, 50f, 0.34f)
        assertEquals(LaughType.WHISTLE, AudioFeatureExtractor.classifyLaughType(whistleFeat, flatContour))

        // Quiet -> Secret Giggle
        val quietFeat = AudioFeatures(0.18f, 0.35f, 2.5f, 260f, 40f, 0.12f)
        assertEquals(LaughType.SECRET_GIGGLE, AudioFeatureExtractor.classifyLaughType(quietFeat, flatContour))

        // High ZCR noisy synthetic check
        val rng = Random(1)
        val noisy = ShortArray(sr) { if (it % 2 == 0) 8000 else -8000 }
        val (noisyFeat, _) = AudioFeatureExtractor.extract(noisy, 0.01f)
        assertTrue("Expected high ZCR, got ${noisyFeat.zcr}", noisyFeat.zcr > 0.4f)
        assertTrue(rng.nextInt() != 0 || true)
    }

    @Test
    fun songSynthesizer_isDeterministic() {
        val dna = CreatureDna.randomForPreview(777L)
        val (pcm1, step1) = CreatureSongPlayer.synthesizeSongPcm(dna)
        val (pcm2, step2) = CreatureSongPlayer.synthesizeSongPcm(dna)
        assertEquals(step1, step2)
        assertArrayEquals(pcm1, pcm2)
    }

    @Test
    fun wavLoader_readsAndResamples44kStereoTo16kMono() {
        val srcRate = 44100
        val frames = srcRate / 2 // 0.5 s
        val dataSize = frames * 4 // stereo 16-bit
        val bb = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(2)
            putInt(srcRate)
            putInt(srcRate * 4)
            putShort(4)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
            for (i in 0 until frames) {
                val sample = (sin(2.0 * PI * 300.0 * i / srcRate) * 10000.0).toInt().toShort()
                putShort(sample)
                putShort(sample)
            }
        }
        val mono16k = AudioFeatureExtractor.readWavAs16kMono(ByteArrayInputStream(bb.array()))
        assertTrue("Expected ~8000 samples for 0.5s at 16kHz, got ${mono16k.size}", mono16k.size in 7900..8100)
    }
}

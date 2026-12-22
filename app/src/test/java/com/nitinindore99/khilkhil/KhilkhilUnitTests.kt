package com.nitinindore99.khilkhil

import com.nitinindore99.khilkhil.audio.AudioFeatureExtractor
import com.nitinindore99.khilkhil.model.AudioFeatures
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.model.CreatureMixer
import com.nitinindore99.khilkhil.model.LaughType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class KhilkhilUnitTests {

    @Test
    fun dna_qrRoundTrip_and_sizeLimit() {
        val dna = CreatureDna(
            seed = 987654321L,
            features = AudioFeatures(0.35f, 0.85f, 4.2f, 320f, 140f, 0.18f),
            contour = FloatArray(16) { (it / 15f).coerceIn(0.05f, 1f) },
            laughType = LaughType.BIRDIE,
            generation = 2,
            name = "Piku",
            parentNames = listOf("Ladoo", "Momo"),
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
        assertEquals(dna.name, decoded.name)
        assertEquals(dna.parentNames, decoded.parentNames)
        assertEquals(dna.isRare, decoded.isRare)
    }

    @Test
    fun dna_badQr_rejected() {
        assertNull(CreatureDna.fromQrString("INVALID:123"))
        assertNull(CreatureDna.fromQrString("KK1:corrupted_base64_data"))
    }

    @Test
    fun mixer_isDeterministicAndOrderIndependent() {
        val a = CreatureDna.randomForPreview(11111L).copy(name = "Alpha")
        val b = CreatureDna.randomForPreview(22222L).copy(name = "Beta")
        val mixAB = CreatureMixer.mix(a, b)
        val mixBA = CreatureMixer.mix(b, a)
        assertEquals(mixAB.seed, mixBA.seed)
        assertEquals(mixAB.generation, mixBA.generation)
        assertEquals(mixAB.laughType, mixBA.laughType)
        assertEquals(mixAB.isRare, mixBA.isRare)
        assertEquals(mixAB.name, mixBA.name)
    }

    @Test
    fun audioFeatures_syntheticSineWave() {
        val sr = AudioFeatureExtractor.SAMPLE_RATE
        val freq = 250f
        val samples = ShortArray(sr * 2) { i ->
            (sin(2.0 * PI * freq * i / sr) * 16000.0).toInt().toShort()
        }
        val (features, contour) = AudioFeatureExtractor.extract(samples, 0.01f)
        assertEquals(16, contour.size)
        assertTrue("Expected medianPitchHz near 250Hz, got ${features.medianPitchHz}", features.medianPitchHz in 200f..300f)
        assertTrue("Expected rmsPeak > 0.2, got ${features.rmsPeak}", features.rmsPeak > 0.2f)
    }
}

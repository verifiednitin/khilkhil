package com.nitinindore99.khilkhil.model

import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import kotlin.math.roundToInt
import kotlin.random.Random

enum class LaughType(val displayName: String, val emoji: String) {
    FIRECRACKER("Firecracker", "🧨"),
    EARTHQUAKE("Earthquake", "🌋"),
    BIRDIE("Birdie", "🐦"),
    WHISTLE("Whistle", "🌬️"),
    SECRET_GIGGLE("Secret Giggle", "🤭"),
    ROCKET("Rocket", "🚀")
}

data class AudioFeatures(
    val rmsMean: Float,
    val rmsPeak: Float,
    val burstsPerSec: Float,
    val medianPitchHz: Float,
    val pitchRangeHz: Float,
    val zcr: Float
)

data class CreatureDna(
    val version: Int = CURRENT_VERSION,
    val seed: Long,
    val features: AudioFeatures,
    val contour: FloatArray, // 16 normalized points in [0f, 1f]
    val laughType: LaughType,
    val generation: Int = 1,
    val name: String = "Khil",
    val parentNames: List<String> = emptyList(),
    val isRare: Boolean = false
) {
    init {
        require(contour.size == CONTOUR_SIZE) { "Contour must have $CONTOUR_SIZE points" }
    }

    fun toQrString(): String {
        val baos = ByteArrayOutputStream()
        val dos = DataOutputStream(baos)
        dos.writeByte(version)
        dos.writeLong(seed)
        dos.writeShort((features.rmsMean.coerceIn(0f, 1f) * 65535f).roundToInt())
        dos.writeShort((features.rmsPeak.coerceIn(0f, 1f) * 65535f).roundToInt())
        dos.writeShort((features.burstsPerSec.coerceIn(0f, 20f) / 20f * 65535f).roundToInt())
        dos.writeShort((features.medianPitchHz.coerceIn(50f, 1200f) - 50f).roundToInt())
        dos.writeShort(features.pitchRangeHz.coerceIn(0f, 1000f).roundToInt())
        dos.writeShort((features.zcr.coerceIn(0f, 1f) * 65535f).roundToInt())
        for (i in 0 until CONTOUR_SIZE) {
            dos.writeByte((contour[i].coerceIn(0f, 1f) * 255f).roundToInt())
        }
        dos.writeByte(laughType.ordinal)
        dos.writeShort(generation.coerceIn(1, 65535))
        dos.writeByte(if (isRare) 1 else 0)

        val nameBytes = name.take(20).toByteArray(Charsets.UTF_8)
        dos.writeByte(nameBytes.size)
        dos.write(nameBytes)

        val parents = parentNames.take(2)
        dos.writeByte(parents.size)
        for (p in parents) {
            val pBytes = p.take(16).toByteArray(Charsets.UTF_8)
            dos.writeByte(pBytes.size)
            dos.write(pBytes)
        }
        dos.flush()

        val payload = baos.toByteArray()
        val crc = CRC32().apply { update(payload) }.value.toInt()
        val withCrc = ByteArrayOutputStream(payload.size + 4).apply {
            write(payload)
            write((crc ushr 24) and 0xFF)
            write((crc ushr 16) and 0xFF)
            write((crc ushr 8) and 0xFF)
            write(crc and 0xFF)
        }.toByteArray()

        val encoded = Base64.encodeToString(
            withCrc,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return "$QR_PREFIX$encoded"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CreatureDna) return false
        return version == other.version &&
            seed == other.seed &&
            features == other.features &&
            contour.contentEquals(other.contour) &&
            laughType == other.laughType &&
            generation == other.generation &&
            name == other.name &&
            parentNames == other.parentNames &&
            isRare == other.isRare
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + seed.hashCode()
        result = 31 * result + features.hashCode()
        result = 31 * result + contour.contentHashCode()
        result = 31 * result + laughType.hashCode()
        result = 31 * result + generation
        result = 31 * result + name.hashCode()
        result = 31 * result + parentNames.hashCode()
        result = 31 * result + isRare.hashCode()
        return result
    }

    companion object {
        const val CURRENT_VERSION = 1
        const val CONTOUR_SIZE = 16
        const val QR_PREFIX = "KK1:"

        fun fromQrString(qr: String): CreatureDna? {
            if (!qr.startsWith(QR_PREFIX)) return null
            return try {
                val raw = Base64.decode(
                    qr.removePrefix(QR_PREFIX),
                    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
                )
                if (raw.size < 41) return null
                val payload = raw.copyOfRange(0, raw.size - 4)
                val expectedCrc = ((raw[raw.size - 4].toInt() and 0xFF) shl 24) or
                    ((raw[raw.size - 3].toInt() and 0xFF) shl 16) or
                    ((raw[raw.size - 2].toInt() and 0xFF) shl 8) or
                    (raw[raw.size - 1].toInt() and 0xFF)
                val actualCrc = CRC32().apply { update(payload) }.value.toInt()
                if (expectedCrc != actualCrc) return null

                val dis = DataInputStream(ByteArrayInputStream(payload))
                val version = dis.readUnsignedByte()
                if (version != CURRENT_VERSION) return null
                val seed = dis.readLong()
                val rmsMean = dis.readUnsignedShort() / 65535f
                val rmsPeak = dis.readUnsignedShort() / 65535f
                val burstsPerSec = dis.readUnsignedShort() / 65535f * 20f
                val medianPitchHz = dis.readUnsignedShort() + 50f
                val pitchRangeHz = dis.readUnsignedShort().toFloat()
                val zcr = dis.readUnsignedShort() / 65535f
                val contour = FloatArray(CONTOUR_SIZE) { dis.readUnsignedByte() / 255f }
                val typeOrd = dis.readUnsignedByte()
                val laughType = LaughType.entries.getOrElse(typeOrd) { LaughType.FIRECRACKER }
                val generation = dis.readUnsignedShort()
                val isRare = dis.readUnsignedByte() == 1

                val nameLen = dis.readUnsignedByte().coerceAtMost(40)
                val nameBytes = ByteArray(nameLen)
                dis.readFully(nameBytes)
                val name = String(nameBytes, Charsets.UTF_8)

                val parentCount = dis.readUnsignedByte().coerceAtMost(2)
                val parents = mutableListOf<String>()
                repeat(parentCount) {
                    val pLen = dis.readUnsignedByte().coerceAtMost(40)
                    val pBytes = ByteArray(pLen)
                    dis.readFully(pBytes)
                    parents.add(String(pBytes, Charsets.UTF_8))
                }

                CreatureDna(
                    version = version,
                    seed = seed,
                    features = AudioFeatures(rmsMean, rmsPeak, burstsPerSec, medianPitchHz, pitchRangeHz, zcr),
                    contour = contour,
                    laughType = laughType,
                    generation = generation,
                    name = name,
                    parentNames = parents,
                    isRare = isRare
                )
            } catch (_: Exception) {
                null
            }
        }

        fun randomForPreview(seed: Long): CreatureDna {
            val rng = Random(seed)
            val pitch = rng.nextFloat() * 550f + 120f
            val bursts = rng.nextFloat() * 7.5f + 1.0f
            val zcr = rng.nextFloat() * 0.45f + 0.05f
            val contour = FloatArray(CONTOUR_SIZE) {
                (0.25f + rng.nextFloat() * 0.7f).coerceIn(0f, 1f)
            }
            val names = listOf(
                "Giggles", "Piku", "Ladoo", "Chintu", "Momo",
                "Zing", "Bubu", "Kiki", "Tutu", "Nori",
                "Puff", "Bloop", "Sparky", "Dodo", "Fizzi"
            )
            return CreatureDna(
                seed = seed,
                features = AudioFeatures(
                    rmsMean = 0.25f + rng.nextFloat() * 0.5f,
                    rmsPeak = 0.5f + rng.nextFloat() * 0.5f,
                    burstsPerSec = bursts,
                    medianPitchHz = pitch,
                    pitchRangeHz = 40f + rng.nextFloat() * 250f,
                    zcr = zcr
                ),
                contour = contour,
                laughType = LaughType.entries[rng.nextInt(LaughType.entries.size)],
                generation = 1,
                name = names[rng.nextInt(names.size)],
                isRare = rng.nextFloat() < 0.12f
            )
        }
    }
}

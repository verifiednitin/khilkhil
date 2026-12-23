package com.nitinindore99.khilkhil.model

import androidx.annotation.StringRes
import com.nitinindore99.khilkhil.R
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.zip.CRC32
import kotlin.math.roundToInt
import kotlin.random.Random

enum class LaughType(
    val emoji: String,
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int
) {
    FIRECRACKER("🧨", R.string.laugh_type_firecracker, R.string.laugh_desc_firecracker),
    EARTHQUAKE("🌋", R.string.laugh_type_earthquake, R.string.laugh_desc_earthquake),
    BIRDIE("🐦", R.string.laugh_type_birdie, R.string.laugh_desc_birdie),
    WHISTLE("🌬️", R.string.laugh_type_whistle, R.string.laugh_desc_whistle),
    SECRET_GIGGLE("🤭", R.string.laugh_type_secret_giggle, R.string.laugh_desc_secret_giggle),
    ROCKET("🚀", R.string.laugh_type_rocket, R.string.laugh_desc_rocket)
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

    fun toBinaryPayload(): ByteArray {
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

        val nameBytes = truncateUtf8(name.ifBlank { "Khil" }, MAX_NAME_BYTES)
        dos.writeByte(nameBytes.size)
        dos.write(nameBytes)

        val parents = parentNames.take(2)
        dos.writeByte(parents.size)
        for (p in parents) {
            val pBytes = truncateUtf8(p, MAX_PARENT_NAME_BYTES)
            dos.writeByte(pBytes.size)
            dos.write(pBytes)
        }
        dos.flush()
        return baos.toByteArray()
    }

    fun toQrString(): String {
        val payload = toBinaryPayload()
        val crc = CRC32().apply { update(payload) }.value.toInt()
        val withCrc = ByteArrayOutputStream(payload.size + 4).apply {
            write(payload)
            write((crc ushr 24) and 0xFF)
            write((crc ushr 16) and 0xFF)
            write((crc ushr 8) and 0xFF)
            write(crc and 0xFF)
        }.toByteArray()

        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(withCrc)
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
        private const val MAX_NAME_BYTES = 24
        private const val MAX_PARENT_NAME_BYTES = 18

        private fun truncateUtf8(input: String, maxBytes: Int): ByteArray {
            val bytes = input.trim().toByteArray(Charsets.UTF_8)
            if (bytes.size <= maxBytes) return bytes
            var end = maxBytes
            while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) {
                end--
            }
            return bytes.copyOf(end)
        }

        fun fromQrString(qr: String): CreatureDna? {
            val trimmed = qr.trim()
            if (!trimmed.startsWith(QR_PREFIX) || trimmed.length > 320) return null
            return try {
                val raw = Base64.getUrlDecoder().decode(trimmed.removePrefix(QR_PREFIX))
                if (raw.size < 45) return null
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
                if (typeOrd !in LaughType.entries.indices) return null
                val laughType = LaughType.entries[typeOrd]
                val generation = dis.readUnsignedShort()
                if (generation < 1) return null
                val rareByte = dis.readUnsignedByte()
                if (rareByte != 0 && rareByte != 1) return null
                val isRare = rareByte == 1

                val nameLen = dis.readUnsignedByte()
                if (nameLen > 40 || dis.available() < nameLen + 1) return null
                val nameBytes = ByteArray(nameLen)
                dis.readFully(nameBytes)
                val name = String(nameBytes, Charsets.UTF_8).ifBlank { "Khil" }

                val parentCount = dis.readUnsignedByte()
                if (parentCount > 2) return null
                val parents = mutableListOf<String>()
                repeat(parentCount) {
                    if (dis.available() < 1) return null
                    val pLen = dis.readUnsignedByte()
                    if (pLen > 40 || dis.available() < pLen) return null
                    val pBytes = ByteArray(pLen)
                    dis.readFully(pBytes)
                    parents.add(String(pBytes, Charsets.UTF_8))
                }
                if (dis.available() != 0) return null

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

        private val CUTE_NAMES = listOf(
            "Giggles", "Piku", "Ladoo", "Chintu", "Momo",
            "Zing", "Bubu", "Kiki", "Tutu", "Nori",
            "Puff", "Bloop", "Sparky", "Dodo", "Fizzi",
            "Chikoo", "Mishi", "Golu", "Tinku", "Pip"
        )

        fun fromAudio(
            seed: Long,
            features: AudioFeatures,
            contour: FloatArray,
            laughType: LaughType
        ): CreatureDna {
            val rng = Random(seed)
            val isRare = rng.nextFloat() < 0.05f // 5% rare golden hatch
            val defaultName = CUTE_NAMES[rng.nextInt(CUTE_NAMES.size)]
            return CreatureDna(
                seed = seed,
                features = features,
                contour = contour,
                laughType = laughType,
                generation = 1,
                name = defaultName,
                parentNames = emptyList(),
                isRare = isRare
            )
        }

        fun randomForPreview(seed: Long): CreatureDna {
            val rng = Random(seed)
            val pitch = rng.nextFloat() * 550f + 120f
            val bursts = rng.nextFloat() * 7.5f + 1.0f
            val zcr = rng.nextFloat() * 0.45f + 0.05f
            val contour = FloatArray(CONTOUR_SIZE) {
                (0.25f + rng.nextFloat() * 0.7f).coerceIn(0f, 1f)
            }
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
                name = CUTE_NAMES[rng.nextInt(CUTE_NAMES.size)],
                isRare = rng.nextFloat() < 0.12f
            )
        }
    }
}

package com.nitinindore99.khilkhil.share

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Pure on-device QR encoding & decoding with ZXing (no INTERNET, no Play Services).
 */
object QrCodec {

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        foreground: Int = Color.rgb(42, 32, 56),
        background: Int = Color.WHITE
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                pixels[rowOffset + x] = if (matrix[x, y]) foreground else background
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    fun decodeFromYuv(
        yuvBytes: ByteArray,
        width: Int,
        height: Int
    ): String? {
        val reader = QRCodeReader()
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)

        // Try original orientation first
        decodeSource(PlanarYUVLuminanceSource(yuvBytes, width, height, 0, 0, width, height, false), reader, hints)?.let {
            return it
        }

        // Rotate 90 degrees for portrait camera sensor buffers
        val rotated = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                rotated[x * height + height - y - 1] = yuvBytes[y * width + x]
            }
        }
        return decodeSource(
            PlanarYUVLuminanceSource(rotated, height, width, 0, 0, height, width, false),
            reader,
            hints
        )
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? {
        val reader = QRCodeReader()
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)

        // Try original and downscaled variants for WhatsApp-compressed/screenshot images
        val candidates = mutableListOf(bitmap)
        if (bitmap.width > 1200 || bitmap.height > 1200) {
            val scale = 1000f / maxOf(bitmap.width, bitmap.height)
            candidates.add(
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(100),
                    (bitmap.height * scale).toInt().coerceAtLeast(100),
                    true
                )
            )
        }

        for (bmp in candidates) {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            decodeSource(source, reader, hints)?.let { return it }

            // Try bottom half crop for tall cards/screenshots where QR sits near the bottom
            if (h > w) {
                val cropTop = h / 3
                val cropH = h - cropTop
                val cropPixels = IntArray(w * cropH)
                bmp.getPixels(cropPixels, 0, w, 0, cropTop, w, cropH)
                decodeSource(RGBLuminanceSource(w, cropH, cropPixels), reader, hints)?.let { return it }
            }
        }
        return null
    }

    private fun decodeSource(
        source: com.google.zxing.LuminanceSource,
        reader: QRCodeReader,
        hints: Map<DecodeHintType, Any>
    ): String? {
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        } catch (_: Exception) {
            try {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), hints).text
            } catch (_: Exception) {
                null
            }
        } finally {
            reader.reset()
        }
    }
}

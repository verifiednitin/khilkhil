package com.nitinindore99.khilkhil.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.renderer.CreatureRenderer
import java.io.File
import java.io.FileOutputStream

/**
 * Renders still QR share cards ("Mix yours with mine"), video end cards,
 * and launches FileProvider share intents without storage permissions.
 */
object ShareHelper {

    fun renderQrCardBitmap(
        dna: CreatureDna,
        laughTypeLabel: String,
        mixPrompt: String,
        appName: String
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            if (dna.isRare) Color.rgb(255, 246, 205) else Color.rgb(255, 243, 234),
            Color.rgb(255, 255, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
        bgPaint.shader = null

        val ink = Color.rgb(42, 32, 56)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // App header badge
        textPaint.textSize = 44f
        textPaint.color = Color.rgb(255, 122, 89)
        canvas.drawText(appName, w * 0.5f, 88f, textPaint)

        // Creature in upper half
        canvas.save()
        canvas.translate(w * 0.15f, 100f)
        CreatureRenderer.draw(
            canvas = canvas,
            width = w * 0.70f,
            height = 500f,
            dna = dna,
            timeMs = 450L,
            energy = 0.55f
        )
        canvas.restore()

        // Name + Laugh type
        textPaint.color = ink
        textPaint.textSize = 62f
        canvas.drawText(dna.name, w * 0.5f, 648f, textPaint)

        textPaint.textSize = 36f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.color = Color.rgb(100, 88, 120)
        val genSuffix = if (dna.generation > 1) " • Gen ${dna.generation}" else ""
        canvas.drawText("${dna.laughType.emoji} $laughTypeLabel$genSuffix", w * 0.5f, 706f, textPaint)

        // Large crisp QR inside rounded white card
        val qrSize = 410
        val qrBmp = QrCodec.generateQrBitmap(dna.toQrString(), qrSize)
        val cardLeft = (w - qrSize) * 0.5f - 28f
        val cardTop = 745f
        val cardRight = cardLeft + qrSize + 56f
        val cardBottom = cardTop + qrSize + 56f

        bgPaint.color = Color.WHITE
        canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 36f, 36f, bgPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.rgb(255, 190, 165)
        }
        canvas.drawRoundRect(RectF(cardLeft, cardTop, cardRight, cardBottom), 36f, 36f, borderPaint)
        canvas.drawBitmap(qrBmp, (w - qrSize) * 0.5f, cardTop + 28f, null)

        // Bottom CTA
        textPaint.color = ink
        textPaint.textSize = 44f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(mixPrompt, w * 0.5f, 1280f, textPaint)

        return bmp
    }

    fun drawVideoEndCard(
        canvas: Canvas,
        width: Float,
        height: Float,
        dna: CreatureDna,
        qrBitmap: Bitmap,
        headline: String,
        appName: String,
        laughTypeLabel: String
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height,
                Color.rgb(255, 240, 228),
                Color.rgb(245, 238, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        // Mini creature at top
        canvas.save()
        canvas.translate(width * 0.25f, height * 0.08f)
        CreatureRenderer.draw(
            canvas = canvas,
            width = width * 0.50f,
            height = height * 0.28f,
            dna = dna,
            timeMs = 500L,
            energy = 0.45f
        )
        canvas.restore()

        val ink = Color.rgb(42, 32, 56)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        textPaint.textSize = 46f
        canvas.drawText(dna.name, width * 0.5f, height * 0.40f, textPaint)

        textPaint.textSize = 30f
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textPaint.color = Color.rgb(100, 88, 120)
        canvas.drawText("${dna.laughType.emoji} $laughTypeLabel", width * 0.5f, height * 0.445f, textPaint)

        // QR card
        val qrDim = (width * 0.52f).toInt()
        val qrLeft = (width - qrDim) * 0.5f
        val qrTop = height * 0.48f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(
            RectF(qrLeft - 24f, qrTop - 24f, qrLeft + qrDim + 24f, qrTop + qrDim + 24f),
            28f, 28f, cardPaint
        )
        canvas.drawBitmap(qrBitmap, null, RectF(qrLeft, qrTop, qrLeft + qrDim, qrTop + qrDim), null)

        // Headline ("What does YOUR laugh look like?")
        textPaint.color = ink
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.textSize = 38f
        drawWrappedCenteredText(canvas, headline, width * 0.5f, qrTop + qrDim + 95f, width * 0.82f, textPaint)

        textPaint.color = Color.rgb(255, 122, 89)
        textPaint.textSize = 44f
        canvas.drawText(appName, width * 0.5f, height * 0.93f, textPaint)
    }

    private fun drawWrappedCenteredText(
        canvas: Canvas,
        text: String,
        cx: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint
    ) {
        val words = text.split(" ")
        var line = ""
        var y = startY
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                canvas.drawText(line, cx, y, paint)
                y += paint.textSize * 1.25f
                line = word
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line, cx, y, paint)
        }
    }

    fun shareImageBitmap(context: Context, bitmap: Bitmap, filename: String, chooserTitle: String) {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        shareFile(context, file, "image/png", chooserTitle)
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}

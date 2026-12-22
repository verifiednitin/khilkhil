package com.nitinindore99.khilkhil.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.nitinindore99.khilkhil.model.CreatureDna
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Single deterministic renderer used by both the Compose UI and MP4 video export.
 * Cuteness first: big shiny eyes, soft squishy body, squash-and-stretch.
 */
object CreatureRenderer {

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bodyPath = Path()
    private val mouthRect = RectF()

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        dna: CreatureDna,
        timeMs: Long,
        energy: Float
    ) {
        val minDim = minOf(width, height)
        if (minDim <= 0f) return

        val cx = width * 0.5f
        val cy = height * 0.54f
        val baseRadius = minDim * 0.29f

        // Squash-and-stretch driven by time & live audio energy
        val t = timeMs / 1000f
        val bounce = sin(t * 4.2f + (dna.seed % 17)).toFloat()
        val e = energy.coerceIn(0f, 1f)
        val scaleX = 1f + 0.06f * bounce + 0.14f * e
        val scaleY = 1f - 0.05f * bounce - 0.10f * e
        val jumpY = -minDim * 0.045f * e - minDim * 0.012f * kotlin.math.abs(bounce)

        val primaryColor = computeBodyColor(dna)
        val accentColor = computeAccentColor(dna, primaryColor)
        val darkInk = Color.rgb(42, 32, 56)

        canvas.save()
        canvas.translate(cx, cy + jumpY)
        canvas.scale(scaleX, scaleY)

        // Soft ground shadow
        bodyPaint.shader = null
        bodyPaint.color = Color.argb(38, 40, 25, 60)
        canvas.drawOval(
            -baseRadius * 0.85f,
            baseRadius * 0.88f,
            baseRadius * 0.85f,
            baseRadius * 1.10f,
            bodyPaint
        )

        // Rare golden aura
        if (dna.isRare) {
            drawGoldenAura(canvas, baseRadius, t)
        }

        // Antennae count driven by burstsPerSec (1..6)
        val antennaCount = (dna.features.burstsPerSec / 1.5f).toInt().coerceIn(1, 6)
        drawAntennae(canvas, baseRadius, antennaCount, t, accentColor, darkInk, minDim)

        // Fluffy fur / soft spikes driven by ZCR (brightness)
        drawFurTufts(canvas, baseRadius, dna.features.zcr, primaryColor, accentColor)

        // Main squishy silhouette modulated by 16-point contour
        buildContourBodyPath(bodyPath, baseRadius, dna.contour)
        bodyPaint.shader = RadialGradient(
            -baseRadius * 0.25f,
            -baseRadius * 0.35f,
            baseRadius * 1.35f,
            lighten(primaryColor, 0.32f),
            primaryColor,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(bodyPath, bodyPaint)
        bodyPaint.shader = null

        // Soft belly patch
        bodyPaint.color = lighten(primaryColor, 0.45f)
        canvas.drawOval(
            -baseRadius * 0.52f,
            baseRadius * 0.08f,
            baseRadius * 0.52f,
            baseRadius * 0.78f,
            bodyPaint
        )

        // Subtle outline
        outlinePaint.color = darkInk
        outlinePaint.strokeWidth = (minDim * 0.014f).coerceAtLeast(2f)
        canvas.drawPath(bodyPath, outlinePaint)

        // Cute little feet
        drawFeet(canvas, baseRadius, accentColor, darkInk, minDim)

        // Big shiny eyes + rosy cheeks + expressive mouth
        drawFace(canvas, baseRadius, t, e, darkInk, minDim)

        canvas.restore()
    }

    private fun computeBodyColor(dna: CreatureDna): Int {
        if (dna.isRare) {
            return Color.rgb(255, 204, 51) // Warm golden
        }
        // Pitch (100..650 Hz) -> Hue (0..330)
        val normPitch = ((dna.features.medianPitchHz - 100f) / 550f).coerceIn(0f, 1f)
        val hue = (normPitch * 310f + (dna.seed % 35)).mod(360f)
        val sat = 0.62f + (dna.features.rmsMean.coerceIn(0f, 1f) * 0.25f)
        val valB = 0.90f
        return Color.HSVToColor(floatArrayOf(hue, sat.coerceIn(0.5f, 0.9f), valB))
    }

    private fun computeAccentColor(dna: CreatureDna, primary: Int): Int {
        if (dna.isRare) return Color.rgb(255, 136, 0)
        val hsv = FloatArray(3)
        Color.colorToHSV(primary, hsv)
        hsv[0] = (hsv[0] + 42f) % 360f
        hsv[1] = (hsv[1] + 0.15f).coerceAtMost(0.95f)
        hsv[2] = (hsv[2] * 0.85f).coerceAtLeast(0.55f)
        return Color.HSVToColor(hsv)
    }

    private fun lighten(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun buildContourBodyPath(path: Path, r: Float, contour: FloatArray) {
        path.reset()
        val n = contour.size
        val ptsX = FloatArray(n)
        val ptsY = FloatArray(n)
        for (i in 0 until n) {
            val angle = (i.toFloat() / n) * (2f * PI.toFloat()) - PI.toFloat() / 2f
            val mod = 0.86f + contour[i] * 0.26f
            // Slightly chubbier bottom for extra cuteness
            val bottomBoost = if (sin(angle) > 0f) 1.08f else 0.96f
            val rad = r * mod * bottomBoost
            ptsX[i] = cos(angle) * rad
            ptsY[i] = sin(angle) * rad
        }
        val startX = (ptsX[n - 1] + ptsX[0]) * 0.5f
        val startY = (ptsY[n - 1] + ptsY[0]) * 0.5f
        path.moveTo(startX, startY)
        for (i in 0 until n) {
            val next = (i + 1) % n
            val midX = (ptsX[i] + ptsX[next]) * 0.5f
            val midY = (ptsY[i] + ptsY[next]) * 0.5f
            path.quadTo(ptsX[i], ptsY[i], midX, midY)
        }
        path.close()
    }

    private fun drawAntennae(
        canvas: Canvas,
        r: Float,
        count: Int,
        t: Float,
        accentColor: Int,
        darkInk: Int,
        minDim: Float
    ) {
        outlinePaint.color = darkInk
        outlinePaint.strokeWidth = (minDim * 0.014f).coerceAtLeast(2f)
        bodyPaint.shader = null
        bodyPaint.color = accentColor

        val spread = 0.38f * (count - 1).coerceAtLeast(1)
        for (i in 0 until count) {
            val frac = if (count == 1) 0f else (i.toFloat() / (count - 1)) - 0.5f
            val baseAngle = -PI.toFloat() / 2f + frac * spread.coerceAtMost(1.3f)
            val sway = sin(t * 5f + i * 1.1f).toFloat() * 0.14f
            val sx = cos(baseAngle) * r * 0.85f
            val sy = sin(baseAngle) * r * 0.85f
            val ex = cos(baseAngle + sway) * r * 1.32f
            val ey = sin(baseAngle + sway) * r * 1.32f

            canvas.drawLine(sx, sy, ex, ey, outlinePaint)
            canvas.drawCircle(ex, ey, r * 0.11f, bodyPaint)
            canvas.drawCircle(ex, ey, r * 0.11f, outlinePaint)
        }
    }

    private fun drawFurTufts(
        canvas: Canvas,
        r: Float,
        zcr: Float,
        primaryColor: Int,
        accentColor: Int
    ) {
        val tuftCount = (4 + (zcr * 16f).toInt()).coerceIn(4, 14)
        bodyPaint.shader = null
        bodyPaint.color = accentColor
        for (i in 0 until tuftCount) {
            val angle = (i.toFloat() / tuftCount) * (2f * PI.toFloat())
            val tx = cos(angle) * r * 0.96f
            val ty = sin(angle) * r * 0.96f
            canvas.drawCircle(tx, ty, r * 0.10f, bodyPaint)
        }
    }

    private fun drawFeet(
        canvas: Canvas,
        r: Float,
        accentColor: Int,
        darkInk: Int,
        minDim: Float
    ) {
        bodyPaint.shader = null
        bodyPaint.color = accentColor
        outlinePaint.color = darkInk
        outlinePaint.strokeWidth = (minDim * 0.012f).coerceAtLeast(2f)

        val footW = r * 0.24f
        val footH = r * 0.15f
        val leftX = -r * 0.36f
        val rightX = r * 0.36f
        val footY = r * 0.92f

        canvas.drawOval(leftX - footW, footY - footH, leftX + footW, footY + footH, bodyPaint)
        canvas.drawOval(leftX - footW, footY - footH, leftX + footW, footY + footH, outlinePaint)

        canvas.drawOval(rightX - footW, footY - footH, rightX + footW, footY + footH, bodyPaint)
        canvas.drawOval(rightX - footW, footY - footH, rightX + footW, footY + footH, outlinePaint)
    }

    private fun drawFace(
        canvas: Canvas,
        r: Float,
        t: Float,
        energy: Float,
        darkInk: Int,
        minDim: Float
    ) {
        val eyeY = -r * 0.12f
        val eyeOffsetX = r * 0.33f
        val eyeR = r * 0.20f

        // Periodic cute blink
        val blinkPhase = (t % 3.6f)
        val isBlinking = blinkPhase > 3.45f

        for (dir in listOf(-1f, 1f)) {
            val ex = dir * eyeOffsetX
            if (isBlinking) {
                outlinePaint.color = darkInk
                outlinePaint.strokeWidth = (minDim * 0.016f).coerceAtLeast(2.5f)
                canvas.drawLine(ex - eyeR * 0.7f, eyeY, ex + eyeR * 0.7f, eyeY, outlinePaint)
            } else {
                // Big dark iris
                eyePaint.color = darkInk
                canvas.drawCircle(ex, eyeY, eyeR, eyePaint)
                // Big primary shine
                eyePaint.color = Color.WHITE
                canvas.drawCircle(ex - eyeR * 0.30f, eyeY - eyeR * 0.30f, eyeR * 0.36f, eyePaint)
                // Tiny secondary shine
                canvas.drawCircle(ex + eyeR * 0.28f, eyeY + eyeR * 0.25f, eyeR * 0.15f, eyePaint)
            }
        }

        // Rosy cheeks
        eyePaint.color = Color.argb(120, 255, 110, 140)
        canvas.drawOval(-r * 0.62f, r * 0.06f, -r * 0.34f, r * 0.22f, eyePaint)
        canvas.drawOval(r * 0.34f, r * 0.06f, r * 0.62f, r * 0.22f, eyePaint)

        // Happy singing/laughing mouth
        val mouthOpen = r * (0.14f + energy * 0.18f)
        mouthRect.set(-r * 0.18f, r * 0.06f, r * 0.18f, r * 0.06f + mouthOpen)
        eyePaint.color = Color.rgb(225, 70, 95)
        canvas.drawArc(mouthRect, 0f, 180f, true, eyePaint)
        outlinePaint.color = darkInk
        outlinePaint.strokeWidth = (minDim * 0.012f).coerceAtLeast(2f)
        canvas.drawArc(mouthRect, 0f, 180f, true, outlinePaint)
    }

    private fun drawGoldenAura(canvas: Canvas, r: Float, t: Float) {
        sparklePaint.color = Color.argb(70, 255, 225, 90)
        canvas.drawCircle(0f, 0f, r * (1.28f + 0.05f * sin(t * 4f)), sparklePaint)
        sparklePaint.color = Color.rgb(255, 245, 160)
        for (i in 0 until 6) {
            val a = t * 1.4f + i * (PI.toFloat() / 3f)
            val sx = cos(a) * r * 1.35f
            val sy = sin(a) * r * 1.35f
            canvas.drawCircle(sx, sy, r * 0.06f, sparklePaint)
        }
    }
}

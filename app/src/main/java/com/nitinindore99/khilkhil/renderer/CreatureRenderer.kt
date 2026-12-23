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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Single deterministic, thread-safe renderer used by BOTH the Compose UI and MP4 video export.
 * Cuteness first: big shiny eyes, soft squishy body, squash-and-stretch.
 *
 * Trait mapping:
 * - Pitch -> primary body hue
 * - Bursts/sec -> 1..6 bouncing antennae
 * - Brightness (ZCR) -> soft fluffy tufts (low) to playful star spikes (high)
 * - Contour (16 pts) -> organic smooth body silhouette
 * - Rare flag -> golden gradient, sparkles & tiny crown
 */
object CreatureRenderer {

    private class DrawScratch {
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val bodyPath = Path()
        val crownPath = Path()
        val spikePath = Path()
        val mouthRect = RectF()
    }

    private val scratchLocal = ThreadLocal.withInitial { DrawScratch() }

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

        val s = scratchLocal.get()!!
        val cx = width * 0.5f
        val cy = height * 0.55f
        val baseRadius = minDim * 0.27f

        // Squash-and-stretch driven by time & live audio energy
        val t = timeMs / 1000f
        val phaseOffset = (dna.seed % 17).toFloat()
        val bounce = sin(t * 4.2f + phaseOffset)
        val e = energy.coerceIn(0f, 1f)
        val scaleX = 1f + 0.055f * bounce + 0.14f * e
        val scaleY = 1f - 0.045f * bounce - 0.10f * e
        val jumpY = -minDim * 0.05f * e - minDim * 0.014f * abs(bounce)

        val primaryColor = computeBodyColor(dna)
        val accentColor = computeAccentColor(dna, primaryColor)
        val darkInk = Color.rgb(42, 32, 56)

        // Ground shadow shrinks slightly as creature jumps
        val shadowScale = (1f - e * 0.22f).coerceIn(0.6f, 1f)
        s.bodyPaint.shader = null
        s.bodyPaint.color = Color.argb(38, 40, 25, 60)
        canvas.drawOval(
            cx - baseRadius * 0.85f * shadowScale,
            cy + baseRadius * 0.90f,
            cx + baseRadius * 0.85f * shadowScale,
            cy + baseRadius * 1.12f,
            s.bodyPaint
        )

        canvas.save()
        canvas.translate(cx, cy + jumpY)
        canvas.scale(scaleX, scaleY)

        // Rare golden aura behind creature
        if (dna.isRare) {
            drawGoldenAura(canvas, s, baseRadius, t)
        }

        // Antennae count driven by burstsPerSec (1..6)
        val antennaCount = (dna.features.burstsPerSec / 1.45f).toInt().coerceIn(1, 6)
        drawAntennae(canvas, s, baseRadius, antennaCount, t, e, accentColor, darkInk, minDim)

        // Fluffy fur (low ZCR) morphing into playful spikes (high ZCR)
        drawFurOrSpikes(canvas, s, baseRadius, dna.features.zcr, accentColor, darkInk, minDim)

        // Main squishy silhouette modulated by 16-point contour
        buildContourBodyPath(s.bodyPath, baseRadius, dna.contour)
        s.bodyPaint.shader = RadialGradient(
            -baseRadius * 0.28f,
            -baseRadius * 0.35f,
            baseRadius * 1.38f,
            lighten(primaryColor, 0.36f),
            primaryColor,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(s.bodyPath, s.bodyPaint)
        s.bodyPaint.shader = null

        // Soft glossy highlight on forehead
        s.bodyPaint.color = Color.argb(72, 255, 255, 255)
        canvas.save()
        canvas.rotate(-22f, -baseRadius * 0.25f, -baseRadius * 0.55f)
        canvas.drawOval(
            -baseRadius * 0.44f,
            -baseRadius * 0.66f,
            -baseRadius * 0.06f,
            -baseRadius * 0.44f,
            s.bodyPaint
        )
        canvas.restore()

        // Soft belly patch
        s.bodyPaint.color = lighten(primaryColor, 0.48f)
        canvas.drawOval(
            -baseRadius * 0.50f,
            baseRadius * 0.10f,
            baseRadius * 0.50f,
            baseRadius * 0.78f,
            s.bodyPaint
        )

        // Crisp dark ink outline
        s.outlinePaint.color = darkInk
        s.outlinePaint.strokeWidth = (minDim * 0.013f).coerceAtLeast(2f)
        canvas.drawPath(s.bodyPath, s.outlinePaint)

        // Rare golden crown
        if (dna.isRare) {
            drawRareCrown(canvas, s, baseRadius, darkInk, minDim)
        }

        // Cute little feet
        drawFeet(canvas, s, baseRadius, accentColor, darkInk, minDim)

        // Big shiny eyes + rosy cheeks + expressive mouth
        drawFace(canvas, s, baseRadius, t, e, darkInk, minDim, dna.seed)

        canvas.restore()
    }

    private fun computeBodyColor(dna: CreatureDna): Int {
        if (dna.isRare) {
            return Color.rgb(255, 206, 56)
        }
        val normPitch = ((dna.features.medianPitchHz - 90f) / 520f).coerceIn(0f, 1f)
        val hue = (normPitch * 310f + ((dna.seed and 0xFFL) % 36L)).mod(360f)
        val sat = (0.58f + dna.features.rmsMean.coerceIn(0f, 1f) * 0.26f).coerceIn(0.50f, 0.88f)
        return Color.HSVToColor(floatArrayOf(hue, sat, 0.94f))
    }

    private fun computeAccentColor(dna: CreatureDna, primary: Int): Int {
        if (dna.isRare) return Color.rgb(255, 138, 0)
        val hsv = FloatArray(3)
        Color.colorToHSV(primary, hsv)
        hsv[0] = (hsv[0] + 45f) % 360f
        hsv[1] = (hsv[1] + 0.14f).coerceAtMost(0.95f)
        hsv[2] = (hsv[2] * 0.86f).coerceAtLeast(0.58f)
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
            val mod = 0.87f + contour[i] * 0.25f
            val bottomBoost = if (sin(angle) > 0f) 1.09f else 0.95f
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
        s: DrawScratch,
        r: Float,
        count: Int,
        t: Float,
        energy: Float,
        accentColor: Int,
        darkInk: Int,
        minDim: Float
    ) {
        s.outlinePaint.color = darkInk
        s.outlinePaint.strokeWidth = (minDim * 0.013f).coerceAtLeast(2f)
        s.bodyPaint.shader = null
        s.bodyPaint.color = accentColor

        val spread = 0.36f * (count - 1).coerceAtLeast(1)
        for (i in 0 until count) {
            val frac = if (count == 1) 0f else (i.toFloat() / (count - 1)) - 0.5f
            val baseAngle = -PI.toFloat() / 2f + frac * spread.coerceAtMost(1.25f)
            val sway = sin(t * (5f + energy * 4f) + i * 1.15f) * (0.12f + energy * 0.14f)
            val sx = cos(baseAngle) * r * 0.82f
            val sy = sin(baseAngle) * r * 0.82f
            val ex = cos(baseAngle + sway) * r * (1.28f + energy * 0.10f)
            val ey = sin(baseAngle + sway) * r * (1.28f + energy * 0.10f)

            canvas.drawLine(sx, sy, ex, ey, s.outlinePaint)
            canvas.drawCircle(ex, ey, r * 0.11f, s.bodyPaint)
            canvas.drawCircle(ex, ey, r * 0.11f, s.outlinePaint)
        }
    }

    private fun drawFurOrSpikes(
        canvas: Canvas,
        s: DrawScratch,
        r: Float,
        zcr: Float,
        accentColor: Int,
        darkInk: Int,
        minDim: Float
    ) {
        val count = (6 + (zcr * 18f).toInt()).coerceIn(6, 16)
        s.bodyPaint.shader = null
        s.bodyPaint.color = accentColor
        s.outlinePaint.color = darkInk
        s.outlinePaint.strokeWidth = (minDim * 0.010f).coerceAtLeast(1.5f)
        val spiky = zcr >= 0.24f

        for (i in 0 until count) {
            val angle = (i.toFloat() / count) * (2f * PI.toFloat())
            val tx = cos(angle) * r * 0.95f
            val ty = sin(angle) * r * 0.95f
            if (spiky) {
                val tipR = r * (1.14f + (zcr * 0.18f).coerceAtMost(0.14f))
                val tipX = cos(angle) * tipR
                val tipY = sin(angle) * tipR
                val perpX = -sin(angle) * r * 0.10f
                val perpY = cos(angle) * r * 0.10f
                s.spikePath.reset()
                s.spikePath.moveTo(tx - perpX, ty - perpY)
                s.spikePath.lineTo(tipX, tipY)
                s.spikePath.lineTo(tx + perpX, ty + perpY)
                s.spikePath.close()
                canvas.drawPath(s.spikePath, s.bodyPaint)
                canvas.drawPath(s.spikePath, s.outlinePaint)
            } else {
                canvas.drawCircle(tx, ty, r * 0.11f, s.bodyPaint)
            }
        }
    }

    private fun drawFeet(
        canvas: Canvas,
        s: DrawScratch,
        r: Float,
        accentColor: Int,
        darkInk: Int,
        minDim: Float
    ) {
        s.bodyPaint.shader = null
        s.bodyPaint.color = accentColor
        s.outlinePaint.color = darkInk
        s.outlinePaint.strokeWidth = (minDim * 0.012f).coerceAtLeast(2f)

        val footW = r * 0.24f
        val footH = r * 0.14f
        val leftX = -r * 0.36f
        val rightX = r * 0.36f
        val footY = r * 0.92f

        canvas.drawOval(leftX - footW, footY - footH, leftX + footW, footY + footH, s.bodyPaint)
        canvas.drawOval(leftX - footW, footY - footH, leftX + footW, footY + footH, s.outlinePaint)

        canvas.drawOval(rightX - footW, footY - footH, rightX + footW, footY + footH, s.bodyPaint)
        canvas.drawOval(rightX - footW, footY - footH, rightX + footW, footY + footH, s.outlinePaint)
    }

    private fun drawFace(
        canvas: Canvas,
        s: DrawScratch,
        r: Float,
        t: Float,
        energy: Float,
        darkInk: Int,
        minDim: Float,
        seed: Long
    ) {
        val eyeY = -r * 0.12f
        val eyeOffsetX = r * 0.33f
        val eyeR = r * 0.205f

        val blinkPhase = (t + (seed % 5) * 0.3f) % 3.8f
        val isBlinking = blinkPhase > 3.64f
        val happySquint = energy > 0.72f

        for (dir in listOf(-1f, 1f)) {
            val ex = dir * eyeOffsetX
            when {
                isBlinking -> {
                    s.outlinePaint.color = darkInk
                    s.outlinePaint.strokeWidth = (minDim * 0.015f).coerceAtLeast(2.5f)
                    canvas.drawLine(ex - eyeR * 0.7f, eyeY, ex + eyeR * 0.7f, eyeY, s.outlinePaint)
                }
                happySquint -> {
                    s.outlinePaint.color = darkInk
                    s.outlinePaint.strokeWidth = (minDim * 0.016f).coerceAtLeast(2.5f)
                    s.mouthRect.set(ex - eyeR * 0.65f, eyeY - eyeR * 0.45f, ex + eyeR * 0.65f, eyeY + eyeR * 0.55f)
                    canvas.drawArc(s.mouthRect, 195f, 150f, false, s.outlinePaint)
                }
                else -> {
                    s.eyePaint.color = darkInk
                    canvas.drawCircle(ex, eyeY, eyeR, s.eyePaint)
                    s.eyePaint.color = Color.WHITE
                    canvas.drawCircle(ex - eyeR * 0.30f, eyeY - eyeR * 0.30f, eyeR * 0.38f, s.eyePaint)
                    canvas.drawCircle(ex + eyeR * 0.28f, eyeY + eyeR * 0.26f, eyeR * 0.15f, s.eyePaint)
                }
            }
        }

        // Rosy cheeks
        s.eyePaint.color = Color.argb(128, 255, 110, 145)
        canvas.drawOval(-r * 0.62f, r * 0.05f, -r * 0.34f, r * 0.21f, s.eyePaint)
        canvas.drawOval(r * 0.34f, r * 0.05f, r * 0.62f, r * 0.21f, s.eyePaint)

        // Happy singing/laughing mouth
        val mouthOpen = r * (0.14f + energy * 0.22f)
        s.mouthRect.set(-r * 0.19f, r * 0.06f, r * 0.19f, r * 0.06f + mouthOpen)
        s.eyePaint.color = Color.rgb(230, 72, 98)
        canvas.drawArc(s.mouthRect, 0f, 180f, true, s.eyePaint)
        s.outlinePaint.color = darkInk
        s.outlinePaint.strokeWidth = (minDim * 0.012f).coerceAtLeast(2f)
        canvas.drawArc(s.mouthRect, 0f, 180f, true, s.outlinePaint)
    }

    private fun drawGoldenAura(canvas: Canvas, s: DrawScratch, r: Float, t: Float) {
        s.sparklePaint.color = Color.argb(72, 255, 225, 90)
        canvas.drawCircle(0f, 0f, r * (1.30f + 0.05f * sin(t * 4f)), s.sparklePaint)
        s.sparklePaint.color = Color.rgb(255, 245, 155)
        for (i in 0 until 6) {
            val a = t * 1.4f + i * (PI.toFloat() / 3f)
            val sx = cos(a) * r * 1.38f
            val sy = sin(a) * r * 1.38f
            canvas.drawCircle(sx, sy, r * 0.065f, s.sparklePaint)
        }
    }

    private fun drawRareCrown(
        canvas: Canvas,
        s: DrawScratch,
        r: Float,
        darkInk: Int,
        minDim: Float
    ) {
        val cw = r * 0.34f
        val ch = r * 0.26f
        val cy = -r * 0.96f
        s.crownPath.reset()
        s.crownPath.moveTo(-cw, cy)
        s.crownPath.lineTo(-cw * 1.1f, cy - ch)
        s.crownPath.lineTo(-cw * 0.35f, cy - ch * 0.45f)
        s.crownPath.lineTo(0f, cy - ch * 1.15f)
        s.crownPath.lineTo(cw * 0.35f, cy - ch * 0.45f)
        s.crownPath.lineTo(cw * 1.1f, cy - ch)
        s.crownPath.lineTo(cw, cy)
        s.crownPath.close()

        s.bodyPaint.shader = null
        s.bodyPaint.color = Color.rgb(255, 225, 80)
        canvas.drawPath(s.crownPath, s.bodyPaint)
        s.outlinePaint.color = darkInk
        s.outlinePaint.strokeWidth = (minDim * 0.011f).coerceAtLeast(1.8f)
        canvas.drawPath(s.crownPath, s.outlinePaint)
    }
}

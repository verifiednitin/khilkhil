package com.nitinindore99.khilkhil.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic, thread-safe egg renderer shared by the Launch UI and MP4 VideoExporter.
 * Supports idle wobble, loudness-driven shaking, playful giggling, jagged cracks, and shell split pop.
 */
object EggRenderer {

    private class EggScratch {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val eggPath = Path()
        val crackPath = Path()
        val rect = RectF()
    }

    private val scratchLocal = ThreadLocal.withInitial { EggScratch() }

    private val CONFETTI_COLORS = intArrayOf(
        Color.rgb(255, 122, 89),
        Color.rgb(255, 206, 56),
        Color.rgb(108, 92, 231),
        Color.rgb(46, 213, 115),
        Color.rgb(255, 107, 157)
    )

    fun drawEgg(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeMs: Long,
        energy: Float,
        crackProgress: Float = 0f,
        giggleAmount: Float = 0f
    ) {
        val minDim = minOf(width, height)
        if (minDim <= 0f) return

        val s = scratchLocal.get()!!
        val t = timeMs / 1000f
        val e = energy.coerceIn(0f, 1f)
        val crack = crackProgress.coerceIn(0f, 1f)
        val giggle = giggleAmount.coerceIn(0f, 1f)

        val cx = width * 0.5f
        val cy = height * 0.52f
        val eggW = minDim * 0.28f
        val eggH = minDim * 0.36f
        val darkInk = Color.rgb(45, 34, 58)

        // Idle wobble + live loudness shake + giggle bounce
        val wobbleDeg = sin(t * 2.6f) * 4.5f +
            sin(t * 26f) * (e * 12f) +
            sin(t * 18f) * (giggle * 10f)
        val jumpY = -minDim * 0.03f * e - minDim * 0.025f * kotlin.math.abs(sin(t * 9f)) * giggle
        val sx = 1f + e * 0.07f + giggle * 0.05f * sin(t * 14f)
        val sy = 1f - e * 0.05f - giggle * 0.04f * sin(t * 14f)

        // Soft ground shadow
        s.fillPaint.shader = null
        s.fillPaint.color = Color.argb(38, 45, 30, 60)
        canvas.drawOval(
            cx - eggW * 0.85f,
            cy + eggH * 0.92f,
            cx + eggW * 0.85f,
            cy + eggH * 1.12f,
            s.fillPaint
        )

        if (crack >= 0.65f) {
            drawConfetti(canvas, s, cx, cy, minDim, (crack - 0.65f) / 0.35f)
        }

        canvas.save()
        canvas.translate(cx, cy + jumpY)
        canvas.rotate(wobbleDeg, 0f, eggH * 0.45f)
        canvas.scale(sx, sy)

        val splitOffset = if (crack > 0.55f) ((crack - 0.55f) / 0.45f) * eggH * 0.48f else 0f
        val shellAlpha = ((1f - ((crack - 0.72f) / 0.28f).coerceIn(0f, 1f)) * 255).toInt()

        if (shellAlpha > 5) {
            buildEggPath(s.eggPath, eggW, eggH)

            // Warm cream-to-peach radial shell
            s.fillPaint.shader = RadialGradient(
                -eggW * 0.28f,
                -eggH * 0.35f,
                eggH * 1.5f,
                Color.argb(shellAlpha, 255, 252, 240),
                Color.argb(shellAlpha, 255, 224, 184),
                Shader.TileMode.CLAMP
            )

            // Draw clipped upper & lower halves when splitting
            if (splitOffset > 1f) {
                canvas.save()
                canvas.translate(0f, -splitOffset)
                canvas.rotate(-splitOffset * 0.14f)
                canvas.clipRect(-eggW * 1.4f, -eggH * 1.3f, eggW * 1.4f, 0f)
                drawEggShellContents(canvas, s, eggW, eggH, shellAlpha, darkInk, minDim, giggle, t)
                canvas.restore()

                canvas.save()
                canvas.translate(0f, splitOffset * 0.55f)
                canvas.clipRect(-eggW * 1.4f, 0f, eggW * 1.4f, eggH * 1.3f)
                drawEggShellContents(canvas, s, eggW, eggH, shellAlpha, darkInk, minDim, giggle, t)
                canvas.restore()
            } else {
                drawEggShellContents(canvas, s, eggW, eggH, shellAlpha, darkInk, minDim, giggle, t)
                if (crack > 0.02f) {
                    drawCracks(canvas, s, eggW, eggH, crack, minDim)
                }
            }
        }

        canvas.restore()
    }

    private fun drawEggShellContents(
        canvas: Canvas,
        s: EggScratch,
        eggW: Float,
        eggH: Float,
        alpha: Int,
        darkInk: Int,
        minDim: Float,
        giggle: Float,
        t: Float
    ) {
        canvas.drawPath(s.eggPath, s.fillPaint)
        s.fillPaint.shader = null

        // Playful pastel spots clipped inside egg
        canvas.save()
        canvas.clipPath(s.eggPath)
        s.fillPaint.color = Color.argb((alpha * 0.45f).toInt(), 255, 138, 108)
        canvas.drawCircle(-eggW * 0.48f, -eggH * 0.35f, eggW * 0.22f, s.fillPaint)
        canvas.drawCircle(eggW * 0.52f, eggH * 0.25f, eggW * 0.26f, s.fillPaint)
        s.fillPaint.color = Color.argb((alpha * 0.40f).toInt(), 255, 204, 92)
        canvas.drawCircle(eggW * 0.42f, -eggH * 0.48f, eggW * 0.16f, s.fillPaint)
        canvas.drawCircle(-eggW * 0.40f, eggH * 0.42f, eggW * 0.18f, s.fillPaint)

        // Glossy shine
        s.fillPaint.color = Color.argb((alpha * 0.55f).toInt(), 255, 255, 255)
        canvas.save()
        canvas.rotate(-22f, -eggW * 0.36f, -eggH * 0.45f)
        canvas.drawOval(-eggW * 0.52f, -eggH * 0.62f, -eggW * 0.22f, -eggH * 0.30f, s.fillPaint)
        canvas.restore()
        canvas.restore()

        // Egg outline
        s.strokePaint.color = Color.argb(alpha, Color.red(darkInk), Color.green(darkInk), Color.blue(darkInk))
        s.strokePaint.strokeWidth = (minDim * 0.015f).coerceAtLeast(2.5f)
        canvas.drawPath(s.eggPath, s.strokePaint)

        // Cute face on the egg (sleepy/curious normally, giggling when non-laugh rejected)
        val eyeY = eggH * 0.05f
        val eyeOffset = eggW * 0.32f
        val eyeR = eggW * 0.11f

        if (giggle > 0.1f) {
            // Happy ^ ^ giggling eyes + blush + laughing mouth
            s.strokePaint.strokeWidth = (minDim * 0.014f).coerceAtLeast(2.2f)
            for (dir in listOf(-1f, 1f)) {
                val ex = dir * eyeOffset
                s.rect.set(ex - eyeR, eyeY - eyeR * 0.6f, ex + eyeR, eyeY + eyeR * 0.6f)
                canvas.drawArc(s.rect, 190f, 160f, false, s.strokePaint)
            }
            s.fillPaint.color = Color.argb((alpha * 0.55f).toInt(), 255, 110, 140)
            canvas.drawOval(-eggW * 0.55f, eyeY + eyeR * 0.6f, -eggW * 0.28f, eyeY + eyeR * 1.6f, s.fillPaint)
            canvas.drawOval(eggW * 0.28f, eyeY + eyeR * 0.6f, eggW * 0.55f, eyeY + eyeR * 1.6f, s.fillPaint)

            val mOpen = eggW * (0.14f + 0.08f * kotlin.math.abs(sin(t * 14f)))
            s.rect.set(-eggW * 0.16f, eyeY + eyeR * 0.8f, eggW * 0.16f, eyeY + eyeR * 0.8f + mOpen)
            s.fillPaint.color = Color.argb(alpha, 230, 75, 100)
            canvas.drawArc(s.rect, 0f, 180f, true, s.fillPaint)
            canvas.drawArc(s.rect, 0f, 180f, true, s.strokePaint)
        } else {
            s.fillPaint.color = Color.argb(alpha, Color.red(darkInk), Color.green(darkInk), Color.blue(darkInk))
            canvas.drawCircle(-eyeOffset, eyeY, eyeR, s.fillPaint)
            canvas.drawCircle(eyeOffset, eyeY, eyeR, s.fillPaint)
            s.fillPaint.color = Color.argb(alpha, 255, 255, 255)
            canvas.drawCircle(-eyeOffset - eyeR * 0.28f, eyeY - eyeR * 0.28f, eyeR * 0.36f, s.fillPaint)
            canvas.drawCircle(eyeOffset - eyeR * 0.28f, eyeY - eyeR * 0.28f, eyeR * 0.36f, s.fillPaint)

            s.strokePaint.strokeWidth = (minDim * 0.011f).coerceAtLeast(2f)
            s.rect.set(-eggW * 0.11f, eyeY + eyeR * 0.9f, eggW * 0.11f, eyeY + eyeR * 1.8f)
            canvas.drawArc(s.rect, 15f, 150f, false, s.strokePaint)
        }
    }

    private fun buildEggPath(path: Path, eggW: Float, eggH: Float) {
        path.reset()
        path.moveTo(0f, -eggH)
        path.cubicTo(
            eggW * 0.72f, -eggH,
            eggW, -eggH * 0.12f,
            eggW, eggH * 0.28f
        )
        path.cubicTo(
            eggW, eggH * 0.80f,
            eggW * 0.56f, eggH,
            0f, eggH
        )
        path.cubicTo(
            -eggW * 0.56f, eggH,
            -eggW, eggH * 0.80f,
            -eggW, eggH * 0.28f
        )
        path.cubicTo(
            -eggW, -eggH * 0.12f,
            -eggW * 0.72f, -eggH,
            0f, -eggH
        )
        path.close()
    }

    private fun drawCracks(
        canvas: Canvas,
        s: EggScratch,
        eggW: Float,
        eggH: Float,
        progress: Float,
        minDim: Float
    ) {
        s.crackPath.reset()
        s.crackPath.moveTo(-eggW * 0.95f, -eggH * 0.02f)
        s.crackPath.lineTo(-eggW * 0.45f, -eggH * 0.14f)
        if (progress > 0.25f) s.crackPath.lineTo(-eggW * 0.10f, eggH * 0.08f)
        if (progress > 0.45f) s.crackPath.lineTo(eggW * 0.35f, -eggH * 0.12f)
        if (progress > 0.65f) s.crackPath.lineTo(eggW * 0.95f, eggH * 0.02f)

        s.strokePaint.color = Color.rgb(255, 112, 67)
        s.strokePaint.strokeWidth = (minDim * 0.015f).coerceAtLeast(3f)
        canvas.drawPath(s.crackPath, s.strokePaint)
    }

    private fun drawConfetti(
        canvas: Canvas,
        s: EggScratch,
        cx: Float,
        cy: Float,
        minDim: Float,
        p: Float
    ) {
        val spread = minDim * (0.15f + p * 0.40f)
        val alpha = ((1f - p * 0.7f) * 255).toInt().coerceIn(0, 255)
        for (i in 0 until 14) {
            val angle = (i.toFloat() / 14f) * (2f * PI.toFloat())
            val dist = spread * (0.7f + (i % 3) * 0.22f)
            val px = cx + cos(angle) * dist
            val py = cy + sin(angle) * dist
            val c = CONFETTI_COLORS[i % CONFETTI_COLORS.size]
            s.fillPaint.color = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
            canvas.drawCircle(px, py, minDim * 0.018f, s.fillPaint)
        }
    }
}

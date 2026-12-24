package com.nitinindore99.balram.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive, kid-friendly Talking-Tom-style animated renderer for Bal Ram (Shri Ram).
 * Supports blinking, lip-syncing to live voice amplitude, listening ripples,
 * joyful laughing expression, blessing wave, and touch-zone detection.
 */
object LordRamRenderer {

    enum class Mood { IDLE, LISTENING, SPEAKING, LAUGHING, BLESSING }
    enum class TouchZone { CROWN, FACE, BOW_HAND, HEART }

    private class RamScratch {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        val rect = RectF()
    }

    private val scratch = ThreadLocal.withInitial { RamScratch() }

    fun hitTestZone(x: Float, y: Float, width: Float, height: Float): TouchZone {
        val ny = if (height > 0f) y / height else 0.5f
        val nx = if (width > 0f) x / width else 0.5f
        return when {
            ny < 0.30f -> TouchZone.CROWN
            ny < 0.52f -> TouchZone.FACE
            nx > 0.65f || nx < 0.35f -> TouchZone.BOW_HAND
            else -> TouchZone.HEART
        }
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeMs: Long,
        voiceEnergy: Float,
        mood: Mood
    ) {
        val minDim = minOf(width, height)
        if (minDim <= 0f) return

        val s = scratch.get()!!
        val t = timeMs / 1000f
        val energy = voiceEnergy.coerceIn(0f, 1f)

        val cx = width * 0.5f
        val cy = height * 0.56f
        val scaleUnit = minDim * 0.36f

        val ink = Color.rgb(38, 26, 46)
        val skinLight = Color.rgb(156, 214, 255)
        val skinBase = Color.rgb(104, 178, 245)
        val goldBright = Color.rgb(255, 216, 77)
        val goldDeep = Color.rgb(244, 160, 0)
        val saffron = Color.rgb(255, 122, 47)

        // Subtle breathing & joyful bounce
        val breathe = sin(t * 2.2f)
        val laughBounce = if (mood == Mood.LAUGHING) abs(sin(t * 11f)) * scaleUnit * 0.08f else 0f
        val speakBounce = energy * scaleUnit * 0.03f
        val bodyY = cy - laughBounce - speakBounce + breathe * scaleUnit * 0.015f

        // 1. Divine golden halo behind head
        val headY = bodyY - scaleUnit * 0.44f
        drawHalo(canvas, s, cx, headY, scaleUnit, t, energy, mood)

        // 2. Listening sound waves around Shri Ram
        if (mood == Mood.LISTENING) {
            for (ring in 0..2) {
                val p = ((t * 0.9f + ring * 0.33f) % 1f)
                val r = scaleUnit * (0.75f + p * 0.72f)
                val alpha = ((1f - p) * 110).toInt().coerceIn(0, 255)
                s.stroke.color = Color.argb(alpha, 255, 152, 0)
                s.stroke.strokeWidth = (minDim * 0.008f).coerceAtLeast(2f)
                canvas.drawCircle(cx, headY, r, s.stroke)
            }
        }

        // 3. Soft pink lotus pedestal below
        drawLotusPedestal(canvas, s, cx, bodyY + scaleUnit * 0.92f, scaleUnit, ink, minDim)

        // 4. Golden Kodanda bow & quiver behind shoulder
        drawBowBehind(canvas, s, cx, bodyY, scaleUnit, goldBright, goldDeep, ink, minDim)

        // 5. Royal body (Pitambari & saffron Angavastram)
        drawBody(canvas, s, cx, bodyY, scaleUnit, saffron, goldBright, goldDeep, skinBase, ink, minDim, t, mood, energy)

        // 6. Cute Bal Ram head, curls, golden Mukut, peacock feather, tilak, shiny eyes, lip-synced mouth
        drawHead(canvas, s, cx, headY, scaleUnit, skinLight, skinBase, goldBright, goldDeep, ink, minDim, t, energy, mood)

        // 7. Joy sparkles when laughing or blessing
        if (mood == Mood.LAUGHING || mood == Mood.BLESSING || energy > 0.35f) {
            drawSparkles(canvas, s, cx, headY, scaleUnit, t)
        }
    }

    private fun drawHalo(
        canvas: Canvas,
        s: RamScratch,
        cx: Float,
        cy: Float,
        u: Float,
        t: Float,
        energy: Float,
        mood: Mood
    ) {
        val pulse = 1f + 0.05f * sin(t * 2.5f) + energy * 0.12f
        val haloR = u * (0.98f + if (mood == Mood.LAUGHING) 0.10f else 0f) * pulse
        s.fill.shader = RadialGradient(
            cx, cy, haloR,
            Color.argb(175, 255, 232, 130),
            Color.argb(0, 255, 195, 65),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, haloR, s.fill)
        s.fill.shader = null

        // Subtle rotating lotus sunbeams
        val rays = 12
        s.fill.color = Color.argb(68, 255, 210, 80)
        for (i in 0 until rays) {
            val angle = t * 0.25f + (i.toFloat() / rays) * (2f * PI.toFloat())
            val rx = cx + cos(angle) * haloR * 0.88f
            val ry = cy + sin(angle) * haloR * 0.88f
            canvas.drawCircle(rx, ry, u * 0.06f, s.fill)
        }
    }

    private fun drawLotusPedestal(
        canvas: Canvas,
        s: RamScratch,
        cx: Float,
        py: Float,
        u: Float,
        ink: Int,
        minDim: Float
    ) {
        s.fill.shader = null
        // Shadow
        s.fill.color = Color.argb(35, 60, 30, 40)
        canvas.drawOval(cx - u * 0.95f, py + u * 0.08f, cx + u * 0.95f, py + u * 0.28f, s.fill)

        // Outer petals
        val petalOffsets = floatArrayOf(-0.62f, -0.32f, 0f, 0.32f, 0.62f)
        s.stroke.color = ink
        s.stroke.strokeWidth = (minDim * 0.008f).coerceAtLeast(1.8f)
        for (i in petalOffsets.indices) {
            val px = cx + petalOffsets[i] * u
            val pw = u * 0.28f
            val ph = u * (0.20f - abs(petalOffsets[i]) * 0.06f)
            s.fill.color = if (i % 2 == 0) Color.rgb(255, 166, 193) else Color.rgb(255, 194, 212)
            s.rect.set(px - pw, py - ph, px + pw, py + ph)
            canvas.drawOval(s.rect, s.fill)
            canvas.drawOval(s.rect, s.stroke)
        }
    }

    private fun drawBowBehind(
        canvas: Canvas,
        s: RamScratch,
        cx: Float,
        cy: Float,
        u: Float,
        goldBright: Int,
        goldDeep: Int,
        ink: Int,
        minDim: Float
    ) {
        // Golden bow curved behind right shoulder
        s.stroke.color = ink
        s.stroke.strokeWidth = (minDim * 0.014f).coerceAtLeast(2.5f)
        s.rect.set(cx + u * 0.18f, cy - u * 0.72f, cx + u * 0.95f, cy + u * 0.55f)
        canvas.drawArc(s.rect, -70f, 145f, false, s.stroke)

        s.stroke.color = goldDeep
        s.stroke.strokeWidth = (minDim * 0.009f).coerceAtLeast(2f)
        canvas.drawArc(s.rect, -70f, 145f, false, s.stroke)

        // Bowstring
        s.stroke.color = Color.argb(180, 255, 248, 225)
        s.stroke.strokeWidth = (minDim * 0.005f).coerceAtLeast(1.2f)
        val topX = cx + u * 0.69f
        val topY = cy - u * 0.67f
        val botX = cx + u * 0.66f
        val botY = cy + u * 0.52f
        canvas.drawLine(topX, topY, botX, botY, s.stroke)

        // Quiver tip behind left shoulder
        s.fill.color = goldBright
        s.rect.set(cx - u * 0.64f, cy - u * 0.45f, cx - u * 0.44f, cy - u * 0.15f)
        canvas.drawRoundRect(s.rect, 10f, 10f, s.fill)
        s.stroke.color = ink
        s.stroke.strokeWidth = (minDim * 0.009f).coerceAtLeast(1.8f)
        canvas.drawRoundRect(s.rect, 10f, 10f, s.stroke)
    }

    private fun drawBody(
        canvas: Canvas,
        s: RamScratch,
        cx: Float,
        cy: Float,
        u: Float,
        saffron: Int,
        goldBright: Int,
        goldDeep: Int,
        skinBase: Int,
        ink: Int,
        minDim: Float,
        t: Float,
        mood: Mood,
        energy: Float
    ) {
        val outlineW = (minDim * 0.011f).coerceAtLeast(2f)
        // Torso (blue complexion with Pitambari dhoti)
        s.path.reset()
        s.path.moveTo(cx - u * 0.42f, cy + u * 0.05f)
        s.path.quadTo(cx - u * 0.48f, cy + u * 0.52f, cx - u * 0.52f, cy + u * 0.88f)
        s.path.quadTo(cx, cy + u * 0.96f, cx + u * 0.52f, cy + u * 0.88f)
        s.path.quadTo(cx + u * 0.48f, cy + u * 0.52f, cx + u * 0.42f, cy + u * 0.05f)
        s.path.close()

        s.fill.shader = LinearGradient(
            cx, cy, cx, cy + u * 0.92f,
            skinBase,
            goldBright,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(s.path, s.fill)
        s.fill.shader = null

        // Golden Pitambari lower robe
        s.path.reset()
        s.path.moveTo(cx - u * 0.45f, cy + u * 0.38f)
        s.path.quadTo(cx, cy + u * 0.46f, cx + u * 0.45f, cy + u * 0.38f)
        s.path.lineTo(cx + u * 0.52f, cy + u * 0.88f)
        s.path.quadTo(cx, cy + u * 0.96f, cx - u * 0.52f, cy + u * 0.88f)
        s.path.close()
        s.fill.color = goldBright
        canvas.drawPath(s.path, s.fill)

        // Saffron Angavastram (royal shoulder sash)
        s.path.reset()
        s.path.moveTo(cx - u * 0.40f, cy + u * 0.04f)
        s.path.quadTo(cx - u * 0.12f, cy + u * 0.45f, cx + u * 0.42f, cy + u * 0.42f)
        s.path.lineTo(cx + u * 0.45f, cy + u * 0.56f)
        s.path.quadTo(cx - u * 0.18f, cy + u * 0.62f, cx - u * 0.44f, cy + u * 0.18f)
        s.path.close()
        s.fill.color = saffron
        canvas.drawPath(s.path, s.fill)

        // Cute Vanamala garland
        s.stroke.color = Color.rgb(255, 243, 196)
        s.stroke.strokeWidth = u * 0.08f
        s.rect.set(cx - u * 0.25f, cy - u * 0.02f, cx + u * 0.25f, cy + u * 0.32f)
        canvas.drawArc(s.rect, 12f, 156f, false, s.stroke)
        val flowerColors = intArrayOf(Color.rgb(255, 110, 145), goldDeep, Color.WHITE)
        for (i in -2..2) {
            val a = (90f + i * 28f) * (PI.toFloat() / 180f)
            val fx = cx + cos(a) * u * 0.25f
            val fy = cy + u * 0.15f + sin(a) * u * 0.17f
            s.fill.color = flowerColors[abs(i) % flowerColors.size]
            canvas.drawCircle(fx, fy, u * 0.045f, s.fill)
        }

        // Torso outline
        s.path.reset()
        s.path.moveTo(cx - u * 0.42f, cy + u * 0.05f)
        s.path.quadTo(cx - u * 0.48f, cy + u * 0.52f, cx - u * 0.52f, cy + u * 0.88f)
        s.path.quadTo(cx, cy + u * 0.96f, cx + u * 0.52f, cy + u * 0.88f)
        s.path.quadTo(cx + u * 0.48f, cy + u * 0.52f, cx + u * 0.42f, cy + u * 0.05f)
        s.path.close()
        s.stroke.color = ink
        s.stroke.strokeWidth = outlineW
        canvas.drawPath(s.path, s.stroke)

        // Arms & hands (left arm waves/blesses on speak/blessing/laugh!)
        val wave = when (mood) {
            Mood.BLESSING -> -u * 0.16f + sin(t * 7f) * u * 0.05f
            Mood.LAUGHING -> -u * 0.10f + sin(t * 10f) * u * 0.07f
            Mood.SPEAKING -> -energy * u * 0.08f
            else -> sin(t * 2.2f) * u * 0.02f
        }
        // Right arm (screen-left): raised gently in Abhaya blessing!
        s.stroke.color = ink
        s.stroke.strokeWidth = u * 0.17f
        canvas.drawLine(cx - u * 0.39f, cy + u * 0.15f, cx - u * 0.62f, cy + u * 0.25f + wave, s.stroke)
        s.stroke.color = skinBase
        s.stroke.strokeWidth = u * 0.13f
        canvas.drawLine(cx - u * 0.39f, cy + u * 0.15f, cx - u * 0.62f, cy + u * 0.25f + wave, s.stroke)

        s.fill.color = skinBase
        canvas.drawCircle(cx - u * 0.63f, cy + u * 0.22f + wave, u * 0.095f, s.fill)
        s.stroke.color = ink
        s.stroke.strokeWidth = outlineW
        canvas.drawCircle(cx - u * 0.63f, cy + u * 0.22f + wave, u * 0.095f, s.stroke)

        // Left arm (screen-right)
        s.stroke.color = ink
        s.stroke.strokeWidth = u * 0.17f
        canvas.drawLine(cx + u * 0.39f, cy + u * 0.15f, cx + u * 0.60f, cy + u * 0.38f - wave * 0.4f, s.stroke)
        s.stroke.color = skinBase
        s.stroke.strokeWidth = u * 0.13f
        canvas.drawLine(cx + u * 0.39f, cy + u * 0.15f, cx + u * 0.60f, cy + u * 0.38f - wave * 0.4f, s.stroke)

        s.fill.color = skinBase
        canvas.drawCircle(cx + u * 0.61f, cy + u * 0.40f - wave * 0.4f, u * 0.09f, s.fill)
        s.stroke.color = ink
        s.stroke.strokeWidth = outlineW
        canvas.drawCircle(cx + u * 0.61f, cy + u * 0.40f - wave * 0.4f, u * 0.09f, s.stroke)
    }

    private fun drawHead(
        canvas: Canvas,
        s: RamScratch,
        cx: Float,
        cy: Float,
        u: Float,
        skinLight: Int,
        skinBase: Int,
        goldBright: Int,
        goldDeep: Int,
        ink: Int,
        minDim: Float,
        t: Float,
        energy: Float,
        mood: Mood
    ) {
        val headR = u * 0.56f
        val outlineW = (minDim * 0.011f).coerceAtLeast(2f)

        // Peacock feather behind crown
        val featherX = cx + headR * 0.32f
        val featherY = cy - headR * 1.48f
        s.stroke.color = Color.rgb(32, 128, 92)
        s.stroke.strokeWidth = (minDim * 0.012f).coerceAtLeast(2f)
        canvas.drawLine(cx + headR * 0.12f, cy - headR * 1.05f, featherX, featherY, s.stroke)
        s.fill.color = Color.rgb(0, 150, 136)
        canvas.drawOval(featherX - headR * 0.14f, featherY - headR * 0.20f, featherX + headR * 0.14f, featherY + headR * 0.12f, s.fill)
        s.fill.color = Color.rgb(255, 213, 79)
        canvas.drawCircle(featherX, featherY - headR * 0.04f, headR * 0.085f, s.fill)
        s.fill.color = Color.rgb(34, 62, 168)
        canvas.drawCircle(featherX, featherY - headR * 0.04f, headR * 0.048f, s.fill)

        // Cute ears + golden earrings (Kundal)
        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * headR * 0.96f
            s.fill.color = skinBase
            canvas.drawCircle(ex, cy + headR * 0.06f, headR * 0.17f, s.fill)
            s.stroke.color = ink
            s.stroke.strokeWidth = outlineW
            canvas.drawCircle(ex, cy + headR * 0.06f, headR * 0.17f, s.stroke)
            s.fill.color = goldBright
            canvas.drawCircle(ex, cy + headR * 0.26f, headR * 0.10f, s.fill)
            canvas.drawCircle(ex, cy + headR * 0.26f, headR * 0.10f, s.stroke)
        }

        // Hair curls behind face
        s.fill.shader = null
        s.fill.color = Color.rgb(34, 24, 50)
        for (ang in -3..3) {
            val a = -PI.toFloat() / 2f + ang * 0.36f
            val hx = cx + cos(a) * headR * 0.96f
            val hy = cy + sin(a) * headR * 0.84f
            canvas.drawCircle(hx, hy, headR * 0.24f, s.fill)
        }

        // Face oval
        s.fill.shader = RadialGradient(
            cx - headR * 0.20f,
            cy - headR * 0.25f,
            headR * 1.3f,
            skinLight,
            skinBase,
            Shader.TileMode.CLAMP
        )
        s.rect.set(cx - headR, cy - headR * 0.94f, cx + headR, cy + headR * 0.94f)
        canvas.drawOval(s.rect, s.fill)
        s.fill.shader = null
        s.stroke.color = ink
        s.stroke.strokeWidth = outlineW
        canvas.drawOval(s.rect, s.stroke)

        // Hair bangs & curls on forehead
        s.fill.color = Color.rgb(34, 24, 50)
        canvas.drawArc(
            RectF(cx - headR * 0.94f, cy - headR * 0.98f, cx + headR * 0.94f, cy - headR * 0.12f),
            190f, 160f, true, s.fill
        )

        // Golden Crown (Mukut)
        s.path.reset()
        s.path.moveTo(cx - headR * 0.70f, cy - headR * 0.72f)
        s.path.lineTo(cx - headR * 0.58f, cy - headR * 1.24f)
        s.path.lineTo(cx - headR * 0.25f, cy - headR * 0.98f)
        s.path.lineTo(cx, cy - headR * 1.42f)
        s.path.lineTo(cx + headR * 0.25f, cy - headR * 0.98f)
        s.path.lineTo(cx + headR * 0.58f, cy - headR * 1.24f)
        s.path.lineTo(cx + headR * 0.70f, cy - headR * 0.72f)
        s.path.close()
        s.fill.shader = LinearGradient(
            cx, cy - headR * 1.42f, cx, cy - headR * 0.72f,
            goldBright, goldDeep, Shader.TileMode.CLAMP
        )
        canvas.drawPath(s.path, s.fill)
        s.fill.shader = null
        s.stroke.color = ink
        s.stroke.strokeWidth = outlineW
        canvas.drawPath(s.path, s.stroke)

        // Crown ruby
        s.fill.color = Color.rgb(229, 57, 53)
        canvas.drawCircle(cx, cy - headR * 0.96f, headR * 0.11f, s.fill)
        canvas.drawCircle(cx, cy - headR * 0.96f, headR * 0.11f, s.stroke)

        // Sacred U-shaped Tilak + Vermilion dot
        s.stroke.color = Color.rgb(255, 248, 214)
        s.stroke.strokeWidth = (minDim * 0.011f).coerceAtLeast(2f)
        s.path.reset()
        s.path.moveTo(cx - headR * 0.12f, cy - headR * 0.58f)
        s.path.lineTo(cx - headR * 0.12f, cy - headR * 0.34f)
        s.path.quadTo(cx, cy - headR * 0.24f, cx + headR * 0.12f, cy - headR * 0.34f)
        s.path.lineTo(cx + headR * 0.12f, cy - headR * 0.58f)
        canvas.drawPath(s.path, s.stroke)
        s.fill.color = Color.rgb(229, 57, 53)
        canvas.drawCircle(cx, cy - headR * 0.40f, headR * 0.065f, s.fill)

        // Expressive eyes
        val eyeY = cy - headR * 0.04f
        val eyeX = headR * 0.38f
        val eyeR = headR * 0.19f
        val blink = (t % 3.7f) > 3.55f

        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * eyeX
            when {
                mood == Mood.LAUGHING -> {
                    s.stroke.color = ink
                    s.stroke.strokeWidth = (minDim * 0.014f).coerceAtLeast(2.6f)
                    s.rect.set(ex - eyeR, eyeY - eyeR * 0.5f, ex + eyeR, eyeY + eyeR * 0.65f)
                    canvas.drawArc(s.rect, 190f, 160f, false, s.stroke)
                }
                blink -> {
                    s.stroke.color = ink
                    s.stroke.strokeWidth = (minDim * 0.013f).coerceAtLeast(2.4f)
                    canvas.drawLine(ex - eyeR * 0.75f, eyeY, ex + eyeR * 0.75f, eyeY, s.stroke)
                }
                else -> {
                    s.fill.color = ink
                    canvas.drawCircle(ex, eyeY, eyeR, s.fill)
                    s.fill.color = Color.WHITE
                    canvas.drawCircle(ex - eyeR * 0.30f, eyeY - eyeR * 0.30f, eyeR * 0.38f, s.fill)
                    canvas.drawCircle(ex + eyeR * 0.25f, eyeY + eyeR * 0.26f, eyeR * 0.16f, s.fill)
                }
            }
            // Gentle curved eyebrows
            s.stroke.color = ink
            s.stroke.strokeWidth = (minDim * 0.009f).coerceAtLeast(1.8f)
            val lift = if (mood == Mood.LISTENING || mood == Mood.LAUGHING) -headR * 0.05f else 0f
            s.rect.set(ex - eyeR * 0.9f, eyeY - eyeR * 1.45f + lift, ex + eyeR * 0.9f, eyeY - eyeR * 0.75f + lift)
            canvas.drawArc(s.rect, 200f, 140f, false, s.stroke)
        }

        // Rosy cheeks
        s.fill.color = Color.argb(125, 255, 118, 148)
        canvas.drawOval(cx - headR * 0.72f, cy + headR * 0.14f, cx - headR * 0.42f, cy + headR * 0.32f, s.fill)
        canvas.drawOval(cx + headR * 0.42f, cy + headR * 0.14f, cx + headR * 0.72f, cy + headR * 0.32f, s.fill)

        // Lip-synced mouth / warm smile
        val mouthW = headR * 0.25f
        val mouthY = cy + headR * 0.28f
        val openAmount = when (mood) {
            Mood.LAUGHING -> headR * (0.20f + 0.10f * abs(sin(t * 14f)))
            Mood.SPEAKING -> headR * (0.06f + energy * 0.22f)
            else -> energy * headR * 0.18f
        }

        if (openAmount > headR * 0.05f) {
            s.rect.set(cx - mouthW, mouthY - openAmount * 0.2f, cx + mouthW, mouthY + openAmount)
            s.fill.color = Color.rgb(218, 72, 98)
            canvas.drawArc(s.rect, 0f, 180f, true, s.fill)
            s.stroke.color = ink
            s.stroke.strokeWidth = outlineW
            canvas.drawArc(s.rect, 0f, 180f, true, s.stroke)
        } else {
            s.stroke.color = ink
            s.stroke.strokeWidth = (minDim * 0.012f).coerceAtLeast(2.2f)
            s.rect.set(cx - mouthW, mouthY - headR * 0.05f, cx + mouthW, mouthY + headR * 0.16f)
            canvas.drawArc(s.rect, 15f, 150f, false, s.stroke)
        }
    }

    private fun drawSparkles(
        canvas: Canvas,
        s: RamScratch,
        cx: Float,
        cy: Float,
        u: Float,
        t: Float
    ) {
        for (i in 0 until 6) {
            val a = t * 2.2f + i * (PI.toFloat() / 3f)
            val dist = u * (1.02f + 0.14f * sin(t * 4f + i))
            val px = cx + cos(a) * dist
            val py = cy + sin(a) * dist * 0.85f
            s.fill.color = if (i % 2 == 0) Color.rgb(255, 224, 92) else Color.rgb(255, 160, 192)
            canvas.drawCircle(px, py, u * 0.048f, s.fill)
        }
    }
}

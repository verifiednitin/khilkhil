package com.nitinindore99.balram.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.nitinindore99.balram.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen interactive 3D Ramji character stage built directly around the rich 3D artwork
 * (`ramji_3d_idol`), enhanced with real-time 3D perspective sway/drag, organic breathing,
 * natural synchronized eye blinking, live voice lip-sync, glowing halo/tilak, and floating petals.
 */
@Composable
fun RamjiIdolStage(
    mood: LordRamRenderer.Mood,
    voiceEnergy: Float,
    onTapZone: (LordRamRenderer.TouchZone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val idolBitmap = ImageBitmap.imageResource(id = R.drawable.ramji_3d_idol)
    val latestOnTap by rememberUpdatedState(onTapZone)

    var frameMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { ms -> frameMs = ms }
        }
    }

    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    // Smoothly spring 3D rotation back to center when touch drag releases
    LaunchedEffect(isDragging, frameMs) {
        if (!isDragging && (abs(dragYaw) > 0.05f || abs(dragPitch) > 0.05f)) {
            dragYaw *= 0.88f
            dragPitch *= 0.88f
        } else if (!isDragging) {
            dragYaw = 0f
            dragPitch = 0f
        }
    }

    val t = frameMs / 1000f
    val energy = voiceEnergy.coerceIn(0f, 1f)

    // 3D motion dynamics matching mood & voice
    val breatheScale = 1f + sin(t * 2.1f) * 0.008f
    val laughHop = if (mood == LordRamRenderer.Mood.LAUGHING) abs(sin(t * 11f)) * 18f else 0f
    val laughSquashY = if (mood == LordRamRenderer.Mood.LAUGHING) 1f + sin(t * 22f) * 0.025f else 1f
    val laughStretchX = if (mood == LordRamRenderer.Mood.LAUGHING) 1f - sin(t * 22f) * 0.018f else 1f

    val ambientYaw = when (mood) {
        LordRamRenderer.Mood.LISTENING -> sin(t * 1.9f) * 3.2f
        LordRamRenderer.Mood.SPEAKING -> sin(t * 3.1f) * (2.0f + energy * 3.5f)
        LordRamRenderer.Mood.LAUGHING -> sin(t * 8.5f) * 5.0f
        LordRamRenderer.Mood.BLESSING -> sin(t * 1.5f) * 2.2f
        LordRamRenderer.Mood.IDLE -> sin(t * 1.1f) * 2.6f
    }
    val tiltZ = when (mood) {
        LordRamRenderer.Mood.LISTENING -> 2.4f + sin(t * 1.8f) * 1.2f
        LordRamRenderer.Mood.LAUGHING -> sin(t * 9.5f) * 2.8f
        LordRamRenderer.Mood.SPEAKING -> sin(t * 2.6f) * (1.2f + energy * 1.8f)
        else -> sin(t * 1.0f) * 1.0f
    }
    val talkNodX = if (mood == LordRamRenderer.Mood.SPEAKING) sin(t * 6.5f) * (1.5f + energy * 3.5f) else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF9E691F),
                        Color(0xFFC28936),
                        Color(0xFF9A6620),
                    ),
                ),
            )
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val zone = LordRamRenderer.hitTestZone(
                        x = offset.x,
                        y = offset.y,
                        width = size.width.toFloat(),
                        height = size.height.toFloat(),
                    )
                    latestOnTap(zone)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragYaw = (dragYaw + dragAmount.x * 0.14f).coerceIn(-24f, 24f)
                        dragPitch = (dragPitch - dragAmount.y * 0.08f).coerceIn(-10f, 10f)
                    },
                )
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    cameraDistance = 16f * density
                    rotationY = (dragYaw + ambientYaw).coerceIn(-28f, 28f)
                    rotationX = (dragPitch + talkNodX).coerceIn(-14f, 14f)
                    rotationZ = tiltZ
                    scaleX = breatheScale * laughStretchX
                    scaleY = breatheScale * laughSquashY
                    translationY = -laughHop
                },
        ) {
            val canvasW = size.width
            val canvasH = size.height
            if (canvasW <= 1f || canvasH <= 1f) return@Canvas

            val imgW = idolBitmap.width.toFloat()
            val imgH = idolBitmap.height.toFloat()
            // Preserve complete figure (hair bun, bow, feet) cleanly on every aspect ratio
            val fitScale = minOf(canvasW / imgW, canvasH / imgH)
            val fillScale = maxOf(canvasW / imgW, canvasH / imgH)
            val drawScale = if (fillScale / fitScale <= 1.28f) fillScale else fitScale
            val drawW = imgW * drawScale
            val drawH = imgH * drawScale
            val drawLeft = (canvasW - drawW) * 0.5f
            val drawTop = (canvasH - drawH) * 0.5f

            // Seamless warm bokeh edge halo behind character
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFE58F).copy(alpha = 0.45f),
                        Color(0xFFD69A40).copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    center = Offset(drawLeft + drawW * 0.52f, drawTop + drawH * 0.25f),
                    radius = drawW * 0.65f,
                ),
                center = Offset(drawLeft + drawW * 0.52f, drawTop + drawH * 0.25f),
                radius = drawW * 0.65f,
            )

            // Draw the 3D Ramji artwork
            drawImage(
                image = idolBitmap,
                dstOffset = IntOffset(drawLeft.roundToInt(), drawTop.roundToInt()),
                dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
            )

            // Soft horizontal vignette when aspect-fitted so edges dissolve smoothly into golden sky
            if (drawLeft > 2f) {
                val featherW = drawW * 0.09f
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFFB37B2D), Color.Transparent),
                        startX = drawLeft,
                        endX = drawLeft + featherW,
                    ),
                    topLeft = Offset(drawLeft - 2f, drawTop),
                    size = Size(featherW + 4f, drawH),
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFB37B2D)),
                        startX = drawLeft + drawW - featherW,
                        endX = drawLeft + drawW,
                    ),
                    topLeft = Offset(drawLeft + drawW - featherW, drawTop),
                    size = Size(featherW + 2f, drawH),
                )
            }

            // Radiant Divine Halo Pulse during Speaking / Blessing / Listening
            val haloAlpha = when (mood) {
                LordRamRenderer.Mood.BLESSING -> 0.55f
                LordRamRenderer.Mood.SPEAKING -> 0.22f + energy * 0.32f
                LordRamRenderer.Mood.LAUGHING -> 0.42f
                LordRamRenderer.Mood.LISTENING -> 0.25f + 0.12f * sin(t * 4f)
                LordRamRenderer.Mood.IDLE -> 0.15f + 0.05f * sin(t * 2f)
            }
            val headCenter = Offset(drawLeft + drawW * 0.518f, drawTop + drawH * 0.245f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF3B0).copy(alpha = haloAlpha),
                        Color(0xFFFFC107).copy(alpha = haloAlpha * 0.45f),
                        Color.Transparent,
                    ),
                    center = headCenter,
                    radius = drawW * 0.44f,
                ),
                center = headCenter,
                radius = drawW * 0.44f,
                blendMode = BlendMode.Screen,
            )

            // Subtle Listening Ripples
            if (mood == LordRamRenderer.Mood.LISTENING) {
                for (ring in 0..1) {
                    val phase = (t * 0.85f + ring * 0.5f) % 1f
                    drawCircle(
                        color = Color(0xFFFFF8D6).copy(alpha = (1f - phase) * 0.38f),
                        radius = drawW * (0.28f + phase * 0.30f),
                        center = headCenter,
                        style = Stroke(width = 3.5f),
                    )
                }
            }

            // Subtle Golden U-Tilak Sparkle Shimmer
            val tilakCenter = Offset(drawLeft + drawW * 0.518f, drawTop + drawH * 0.228f)
            val tilakGlow = 0.28f + 0.22f * sin(t * 3.4f) + energy * 0.35f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFDE7).copy(alpha = tilakGlow.coerceAtMost(0.75f)),
                        Color.Transparent,
                    ),
                    center = tilakCenter,
                    radius = drawW * 0.065f,
                ),
                center = tilakCenter,
                radius = drawW * 0.065f,
                blendMode = BlendMode.Screen,
            )

            // Natural Synchronized Eye Blinking matched to sampled eyelid colors (#814427 -> #D69B79)
            val blinkCycle = t % 3.6f
            val blinkAmt = if (blinkCycle > 3.42f) {
                1f - abs(blinkCycle - 3.51f) / 0.09f
            } else {
                0f
            }.coerceIn(0f, 1f)

            val laughEyeCurve = if (mood == LordRamRenderer.Mood.LAUGHING) 0.45f else 0f
            val lidClose = maxOf(blinkAmt, laughEyeCurve)
            if (lidClose > 0.04f) {
                drawSculptedEyelid(
                    centerX = drawLeft + drawW * 0.436f,
                    centerY = drawTop + drawH * 0.285f,
                    rx = drawW * 0.048f,
                    ry = drawH * 0.024f,
                    closeAmount = lidClose,
                )
                drawSculptedEyelid(
                    centerX = drawLeft + drawW * 0.606f,
                    centerY = drawTop + drawH * 0.285f,
                    rx = drawW * 0.048f,
                    ry = drawH * 0.024f,
                    closeAmount = lidClose,
                )
            }

            // Real-Time Feathered Lip-Sync & Joyful Laughing Mouth at exact landmark (0.521, 0.351)
            val mouthOpen = when (mood) {
                LordRamRenderer.Mood.LAUGHING -> 0.55f + 0.35f * abs(sin(t * 12f))
                LordRamRenderer.Mood.SPEAKING -> (energy * 0.92f).coerceIn(0f, 0.95f)
                else -> 0f
            }
            if (mouthOpen > 0.09f) {
                drawFeatheredTalkingMouth(
                    cx = drawLeft + drawW * 0.521f,
                    cy = drawTop + drawH * 0.351f,
                    mouthW = drawW * 0.112f,
                    maxH = drawH * 0.028f,
                    openAmount = mouthOpen,
                    isLaughing = mood == LordRamRenderer.Mood.LAUGHING,
                )
            }

            // Floating Golden Temple Petals & Sparkles
            val boost = if (mood == LordRamRenderer.Mood.LAUGHING || mood == LordRamRenderer.Mood.BLESSING) 1.5f else 1f
            for (i in 0 until 10) {
                val fx = canvasW * (0.08f + ((i * 0.19f + 0.05f * sin(t * 0.7f + i)) % 0.86f))
                val fy = canvasH * (1f - ((t * (0.07f + (i % 3) * 0.02f) + i * 0.13f) % 1.05f))
                val r = (4f + (i % 4) * 2.5f) * boost
                val alpha = (0.35f + 0.35f * abs(cos(t * 2f + i))).coerceAtMost(0.8f)
                drawCircle(
                    color = if (i % 3 == 0) Color(0xFFFFD1DC).copy(alpha = alpha * 0.85f) else Color(0xFFFFE57F).copy(alpha = alpha),
                    radius = r,
                    center = Offset(fx, fy),
                )
            }
        }
    }
}

private fun DrawScope.drawSculptedEyelid(
    centerX: Float,
    centerY: Float,
    rx: Float,
    ry: Float,
    closeAmount: Float,
) {
    val lidBottom = centerY - ry + (2f * ry * closeAmount)
    val lidHeight = (2f * ry * closeAmount).coerceAtLeast(2f)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF915434),
                Color(0xFFC4845E),
                Color(0xFFD69B79),
            ),
            startY = centerY - ry,
            endY = lidBottom,
        ),
        topLeft = Offset(centerX - rx, centerY - ry),
        size = Size(rx * 2f, lidHeight),
    )
    // Gentle curved dark lash line along the eyelid edge
    val lashPath = Path().apply {
        moveTo(centerX - rx * 0.94f, centerY)
        quadraticTo(centerX, lidBottom + ry * 0.18f, centerX + rx * 0.94f, centerY)
    }
    drawPath(
        path = lashPath,
        color = Color(0xFF281008).copy(alpha = 0.88f * closeAmount),
        style = Stroke(width = (ry * 0.22f).coerceAtLeast(2.2f), cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawFeatheredTalkingMouth(
    cx: Float,
    cy: Float,
    mouthW: Float,
    maxH: Float,
    openAmount: Float,
    isLaughing: Boolean,
) {
    val curH = maxH * (0.30f + openAmount * 0.78f)
    val curW = mouthW * (0.88f + openAmount * 0.18f)

    // Soft feathered skin blend around mouth edges so mouth opening transitions naturally
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF56130F).copy(alpha = 0.92f),
                Color(0xFF9E3024).copy(alpha = 0.80f),
                Color(0xFFC47D55).copy(alpha = 0.25f),
                Color.Transparent,
            ),
            center = Offset(cx, cy + curH * 0.12f),
            radius = maxOf(curW, curH) * 0.65f,
        ),
        topLeft = Offset(cx - curW * 0.56f, cy - curH * 0.35f),
        size = Size(curW * 1.12f, curH * 1.25f),
    )

    // Warm dark interior mouth cavity
    val cavityTop = cy - curH * 0.18f
    drawOval(
        color = Color(0xFF470E0B),
        topLeft = Offset(cx - curW * 0.42f, cavityTop),
        size = Size(curW * 0.84f, curH * 0.85f),
    )

    // Subtle upper smile highlight when talking loudly or laughing
    if (openAmount > 0.32f || isLaughing) {
        drawOval(
            color = Color(0xFFFFF6F0).copy(alpha = 0.88f),
            topLeft = Offset(cx - curW * 0.30f, cavityTop + curH * 0.08f),
            size = Size(curW * 0.60f, curH * 0.22f),
        )
    }

    // Rosy tongue inside bottom cavity
    if (openAmount > 0.38f) {
        drawOval(
            color = Color(0xFFD95A52).copy(alpha = 0.86f),
            topLeft = Offset(cx - curW * 0.26f, cavityTop + curH * 0.44f),
            size = Size(curW * 0.52f, curH * 0.34f),
        )
    }

    // Soft curved upper/lower lip contour
    val lowerLip = Path().apply {
        moveTo(cx - curW * 0.46f, cy)
        quadraticTo(cx, cavityTop + curH * 1.02f, cx + curW * 0.46f, cy)
    }
    drawPath(
        path = lowerLip,
        color = Color(0xFFB33B2C).copy(alpha = 0.72f),
        style = Stroke(width = 2.4f, cap = StrokeCap.Round),
    )
}

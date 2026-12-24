package com.nitinindore99.balram.renderer

import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

/**
 * Composable 3D Stage wrapping GLSurfaceView + Ram3dGlRenderer.
 * Supports smooth interactive 3D rotation via touch-drag (with spring return)
 * and tap zone detection (CROWN, FACE, BOW_HAND, HEART).
 */
@Composable
fun Ram3dStageView(
    mood: LordRamRenderer.Mood,
    voiceEnergy: Float,
    onTapZone: (LordRamRenderer.TouchZone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnTap by rememberUpdatedState(onTapZone)

    val renderer = remember { Ram3dGlRenderer() }
    var targetYaw by remember { mutableFloatStateOf(0f) }
    var targetPitch by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    // Update live animation uniforms safely
    LaunchedEffect(mood, voiceEnergy, targetYaw, targetPitch) {
        renderer.mood = mood
        renderer.voiceEnergy = voiceEnergy
        renderer.dragYawDeg = targetYaw
        renderer.dragPitchDeg = targetPitch
    }

    // Spring gently back to front-facing pose after user finishes rotating 3D Ramji
    LaunchedEffect(isDragging) {
        if (!isDragging && (targetYaw != 0f || targetPitch != 0f)) {
            delay(350L)
            targetYaw = 0f
            targetPitch = 0f
        }
    }

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            holder.setFormat(PixelFormat.TRANSLUCENT)
            setZOrderOnTop(false)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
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
                        targetYaw = (targetYaw + dragAmount.x * 0.25f).coerceIn(-42f, 42f)
                        targetPitch = (targetPitch + dragAmount.y * 0.14f).coerceIn(-16f, 16f)
                    },
                )
            },
    )
}

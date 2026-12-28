package com.nitinindore99.balram.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "CameraPreviewBox"
private const val FRAME_INTERVAL_MS = 2000L
private const val MAX_FRAME_DIM = 320

/**
 * Compact CameraX preview + 1 FPS downscaled JPEG analyzer for Gemini Live vision mode.
 * Allows Bal Ram to gently see drawings, toys, or smiling faces shown by the child.
 */
@Composable
fun CameraPreviewBox(
    onFrameJpeg: (ByteArray) -> Unit,
    modifier: Modifier = Modifier,
    lensFacing: Int = CameraSelector.LENS_FACING_FRONT,
    showSwitchButton: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnFrame by rememberUpdatedState(onFrameJpeg)
    var localLensOverride by remember(lensFacing) { mutableIntStateOf(lensFacing) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val lastSentAtMs = remember { AtomicLong(0L) }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    DisposableEffect(lifecycleOwner, localLensOverride) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        val listener = Runnable {
            try {
                val cameraProvider = providerFuture.get()
                boundProvider = cameraProvider
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            android.util.Size(480, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                        ),
                    )
                    .build()

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val now = System.currentTimeMillis()
                    if (now - lastSentAtMs.get() >= FRAME_INTERVAL_MS) {
                        val jpeg = convertProxyToScaledJpeg(imageProxy)
                        if (jpeg != null) {
                            lastSentAtMs.set(now)
                            latestOnFrame(jpeg)
                        }
                    } else {
                        imageProxy.close()
                    }
                }

                val primarySelector = CameraSelector.Builder()
                    .requireLensFacing(localLensOverride)
                    .build()
                val selector = if (cameraProvider.hasCamera(primarySelector)) {
                    primarySelector
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis,
                )
            } catch (e: Exception) {
                Log.w(TAG, "Unable to bind camera preview", e)
            }
        }

        providerFuture.addListener(listener, mainExecutor)

        onDispose {
            boundProvider?.unbindAll()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
        if (showSwitchButton) {
            IconButton(
                onClick = {
                    localLensOverride = if (localLensOverride == CameraSelector.LENS_FACING_FRONT) {
                        CameraSelector.LENS_FACING_BACK
                    } else {
                        CameraSelector.LENS_FACING_FRONT
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cameraswitch,
                    contentDescription = "Switch camera",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun convertProxyToScaledJpeg(imageProxy: ImageProxy): ByteArray? {
    return try {
        val raw = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees

        val rotated = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val result = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (result !== raw) raw.recycle()
            result
        } else {
            raw
        }

        val maxSide = maxOf(rotated.width, rotated.height)
        val scaled = if (maxSide > MAX_FRAME_DIM) {
            val ratio = MAX_FRAME_DIM.toFloat() / maxSide.toFloat()
            val targetW = (rotated.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (rotated.height * ratio).toInt().coerceAtLeast(1)
            val out = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
            if (out !== rotated) rotated.recycle()
            out
        } else {
            rotated
        }

        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 68, baos)
        scaled.recycle()
        baos.toByteArray()
    } catch (e: Exception) {
        Log.w(TAG, "Failed to encode camera frame", e)
        null
    } finally {
        imageProxy.close()
    }
}

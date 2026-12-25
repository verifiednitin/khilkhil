package com.nitinindore99.balram.renderer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.view.Choreographer
import android.view.MotionEvent
import android.view.TextureView
import android.view.ViewConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.android.UiHelper
import com.google.android.filament.utils.Manipulator
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure-Kotlin state machine coordinating baby_ram.glb animations, 0.25s crossfades,
 * touch hit-zone mapping, and live audio-driven "Mouth" node Y scaling.
 */
internal class BabyRamStageController {

    data class FrameOutput(
        val currentClip: String,
        val currentTimeSec: Float,
        val prevClip: String?,
        val prevTimeSec: Float,
        val crossFadeAlpha: Float,
        val mouthScaleY: Float?,
    )

    var currentClip: String = CLIP_IDLE
        private set
    var currentTimeSec: Float = 0f
        private set
    var currentLooping: Boolean = true
        private set
    var isOneShotPlaying: Boolean = false
        private set

    var prevClip: String? = null
        private set
    var prevTimeSec: Float = 0f
        private set
    private var prevLooping: Boolean = true
    private var crossFadeElapsedSec: Float = 0f

    var currentMood: LordRamRenderer.Mood = LordRamRenderer.Mood.IDLE
        private set
    var smoothedVoiceEnergy: Float = 0f
        private set

    private var torsoTapIndex: Int = 0
    private var armTapIndex: Int = 0

    fun setMood(mood: LordRamRenderer.Mood) {
        if (currentMood == mood) return
        currentMood = mood
        if (isOneShotPlaying) {
            return
        }
        val target = restingClipFor(mood)
        val shouldLoop = target != CLIP_NAMASTE
        if (currentClip != target) {
            startCrossFadeTo(target, loop = shouldLoop, oneShot = !shouldLoop)
        }
    }

    fun triggerTouchTap(
        normX: Float,
        normY: Float,
        aspect: Float,
    ): LordRamRenderer.TouchZone {
        val (clip, zone) = resolveTapAnimationAndZone(normX, normY, aspect)
        startCrossFadeTo(clip, loop = false, oneShot = true)
        return zone
    }

    fun resolveTapAnimationAndZone(
        normX: Float,
        normY: Float,
        aspect: Float,
    ): Pair<String, LordRamRenderer.TouchZone> {
        val safeAspect = aspect.coerceAtLeast(0.3f)
        val safeX = normX.coerceIn(0f, 1f)
        val safeY = normY.coerceIn(0f, 1f)

        val camZ = max(BASE_CAMERA_DISTANCE, PORTRAIT_FIT_FACTOR / safeAspect)
        val halfH = camZ * tan(HALF_VERTICAL_FOV_RAD).toFloat()
        val worldY = CAMERA_TARGET_Y + (0.5f - safeY) * 2f * halfH
        val worldX = (safeX - 0.5f) * 2f * halfH * safeAspect

        return when {
            worldY > 1.70f -> CLIP_HEAD_TAP to LordRamRenderer.TouchZone.CROWN
            worldY > 1.32f && abs(worldX) < 0.35f -> CLIP_WAVE to LordRamRenderer.TouchZone.FACE
            worldY > 0.80f -> {
                if (abs(worldX) >= 0.25f) {
                    val clip = ARM_TAP_SEQUENCE[armTapIndex % ARM_TAP_SEQUENCE.size]
                    armTapIndex += 1
                    clip to LordRamRenderer.TouchZone.BOW_HAND
                } else {
                    val clip = TORSO_TAP_SEQUENCE[torsoTapIndex % TORSO_TAP_SEQUENCE.size]
                    torsoTapIndex += 1
                    clip to LordRamRenderer.TouchZone.HEART
                }
            }
            else -> CLIP_JUMP to LordRamRenderer.TouchZone.HEART
        }
    }

    fun step(
        dtSec: Float,
        rawVoiceEnergy: Float,
        clipDurations: Map<String, Float>,
    ): FrameOutput {
        val dt = dtSec.coerceIn(0f, MAX_FRAME_STEP_SEC)
        val currentDuration = (clipDurations[currentClip] ?: DEFAULT_CLIP_DURATION_SEC)
            .coerceAtLeast(MIN_CLIP_DURATION_SEC)

        currentTimeSec += dt
        if (currentLooping) {
            currentTimeSec %= currentDuration
        } else if (currentTimeSec >= currentDuration) {
            val restClip = if (currentClip == CLIP_NAMASTE) {
                CLIP_IDLE
            } else {
                restingClipFor(currentMood)
            }
            // Keep final frame of finished one-shot as crossfade source
            startCrossFadeTo(
                nextClip = restClip,
                loop = true,
                oneShot = false,
                sourceTimeOverride = currentDuration,
            )
        }

        var alpha = 1f
        val previous = prevClip
        if (previous != null) {
            val prevDuration = (clipDurations[previous] ?: DEFAULT_CLIP_DURATION_SEC)
                .coerceAtLeast(MIN_CLIP_DURATION_SEC)
            prevTimeSec += dt
            prevTimeSec = if (prevLooping) {
                prevTimeSec % prevDuration
            } else {
                prevTimeSec.coerceAtMost(prevDuration)
            }
            crossFadeElapsedSec += dt
            alpha = (crossFadeElapsedSec / CROSSFADE_DURATION_SEC).coerceIn(0f, 1f)
            if (alpha >= 1f) {
                prevClip = null
            }
        }

        val clampedEnergy = rawVoiceEnergy.coerceIn(0f, 1f)
        val rate = if (clampedEnergy >= smoothedVoiceEnergy) MOUTH_ATTACK_SPEED else MOUTH_RELEASE_SPEED
        val blend = (dt * rate).coerceIn(0f, 1f)
        smoothedVoiceEnergy += (clampedEnergy - smoothedVoiceEnergy) * blend

        val mouthActive =
            currentMood == LordRamRenderer.Mood.SPEAKING ||
                currentMood == LordRamRenderer.Mood.LAUGHING ||
                smoothedVoiceEnergy > MOUTH_ACTIVE_THRESHOLD
        val mouthScaleY = if (mouthActive) {
            1f + (smoothedVoiceEnergy * MOUTH_MAX_EXTRA_SCALE_Y).coerceIn(0f, MOUTH_MAX_EXTRA_SCALE_Y)
        } else {
            null
        }

        return FrameOutput(
            currentClip = currentClip,
            currentTimeSec = currentTimeSec,
            prevClip = prevClip,
            prevTimeSec = prevTimeSec,
            crossFadeAlpha = alpha,
            mouthScaleY = mouthScaleY,
        )
    }

    private fun startCrossFadeTo(
        nextClip: String,
        loop: Boolean,
        oneShot: Boolean,
        sourceTimeOverride: Float? = null,
    ) {
        if (currentClip == nextClip && !oneShot) {
            currentLooping = loop
            isOneShotPlaying = false
            return
        }
        prevClip = currentClip
        prevTimeSec = sourceTimeOverride ?: currentTimeSec
        prevLooping = currentLooping
        crossFadeElapsedSec = 0f

        currentClip = nextClip
        currentTimeSec = 0f
        currentLooping = loop
        isOneShotPlaying = oneShot
    }

    private fun restingClipFor(mood: LordRamRenderer.Mood): String = when (mood) {
        LordRamRenderer.Mood.SPEAKING -> CLIP_TALK
        LordRamRenderer.Mood.LAUGHING -> CLIP_DANCE
        LordRamRenderer.Mood.BLESSING -> CLIP_NAMASTE
        LordRamRenderer.Mood.IDLE, LordRamRenderer.Mood.LISTENING -> CLIP_IDLE
    }

    companion object {
        const val CLIP_IDLE = "Idle"
        const val CLIP_WAVE = "Wave"
        const val CLIP_JUMP = "Jump"
        const val CLIP_DANCE = "Dance"
        const val CLIP_NAMASTE = "Namaste"
        const val CLIP_TALK = "Talk"
        const val CLIP_SPIN = "Spin"
        const val CLIP_HEAD_TAP = "HeadTap"

        const val CROSSFADE_DURATION_SEC = 0.25f
        const val MOUTH_MAX_EXTRA_SCALE_Y = 3.0f

        private const val CAMERA_TARGET_Y = 1.20f
        private const val BASE_CAMERA_DISTANCE = 6.2f
        private const val PORTRAIT_FIT_FACTOR = 3.8f
        private const val HALF_VERTICAL_FOV_RAD = 15.0 * PI / 180.0
        private const val MAX_FRAME_STEP_SEC = 0.05f
        private const val DEFAULT_CLIP_DURATION_SEC = 1.5f
        private const val MIN_CLIP_DURATION_SEC = 0.05f
        private const val MOUTH_ATTACK_SPEED = 20f
        private const val MOUTH_RELEASE_SPEED = 11f
        private const val MOUTH_ACTIVE_THRESHOLD = 0.018f

        private val ARM_TAP_SEQUENCE = listOf(CLIP_SPIN, CLIP_WAVE, CLIP_DANCE)
        private val TORSO_TAP_SEQUENCE = listOf(CLIP_NAMASTE, CLIP_SPIN, CLIP_DANCE)
    }
}

private object FilamentInitGuard {
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                Utils.init()
                initialized = true
            }
        }
    }
}

/**
 * Interactive offline 3D Lord Ram stage powered by Google Filament and bundled baby_ram.glb.
 * Plays Idle by default, crossfades smoothly across animations on touch/mood, supports
 * 3D orbit gestures, and scales the "Mouth" node Y axis from live/TTS audio volume.
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun RamjiIdolStage(
    mood: LordRamRenderer.Mood,
    voiceEnergy: Float,
    onTapZone: (LordRamRenderer.TouchZone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val latestVoiceEnergy by rememberUpdatedState(voiceEnergy)
    val latestOnTapZone by rememberUpdatedState(onTapZone)
    val controller = remember { BabyRamStageController() }

    LaunchedEffect(mood) {
        controller.setMood(mood)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Warm golden radial backdrop matching baby_ram_demo reference
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.50f, size.height * 0.35f)
            val radius = max(size.width, size.height) * 0.78f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFE9A0),
                        Color(0xFFE7B64C),
                        Color(0xFFC98A12),
                    ),
                    center = center,
                    radius = radius.coerceAtLeast(1f),
                ),
            )
        }

        val widthPx = with(density) { maxWidth.toPx().toInt().coerceAtLeast(1) }
        val heightPx = with(density) { maxHeight.toPx().toInt().coerceAtLeast(1) }

        val stageHolder = remember {
            FilamentStageHolder(
                context = context,
                initialWidthPx = widthPx,
                initialHeightPx = heightPx,
                controller = controller,
                voiceEnergyProvider = { latestVoiceEnergy },
                onTapZoneCallback = { zone -> latestOnTapZone(zone) },
            )
        }

        LaunchedEffect(stageHolder) {
            val glbBuffer = withContext(Dispatchers.IO) {
                loadAssetDirectBuffer(context, ASSET_BABY_RAM_GLB)
            }
            stageHolder.loadGlbBuffer(glbBuffer)
        }

        DisposableEffect(lifecycleOwner, stageHolder) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> stageHolder.setResumed(true)
                    Lifecycle.Event.ON_PAUSE -> stageHolder.setResumed(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                stageHolder.destroy()
            }
        }

        AndroidView(
            factory = { stageHolder.textureView },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private class FilamentStageHolder(
    context: Context,
    initialWidthPx: Int,
    initialHeightPx: Int,
    private val controller: BabyRamStageController,
    private val voiceEnergyProvider: () -> Float,
    private val onTapZoneCallback: (LordRamRenderer.TouchZone) -> Unit,
) {
    val textureView: TextureView

    private val engine: Engine
    private val uiHelper: UiHelper
    private val modelViewer: ModelViewer
    private val cubemapTexture: Texture
    private val indirectLight: IndirectLight

    private val clipIndices = mutableMapOf<String, Int>()
    private val clipDurations = mutableMapOf<String, Float>()
    private var mouthEntity: Int = 0
    private val mouthMatrix = FloatArray(16)

    private val choreographer = Choreographer.getInstance()
    private var lastFrameNanos = 0L
    private var isResumed = true
    private var isDestroyed = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (isDestroyed || !isResumed) return
            choreographer.postFrameCallback(this)

            val dtSec = if (lastFrameNanos == 0L) {
                1f / 60f
            } else {
                ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat()
            }
            lastFrameNanos = frameTimeNanos

            applyAnimationFrame(dtSec)
            modelViewer.render(frameTimeNanos)
        }
    }

    init {
        FilamentInitGuard.ensureInitialized()

        engine = Engine.create()
        uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
            isOpaque = false
        }

        val initAspect = (initialWidthPx.toFloat() / initialHeightPx.toFloat().coerceAtLeast(1f))
            .coerceAtLeast(0.3f)
        val initCamZ = max(6.2f, 3.8f / initAspect)
        val manipulator = Manipulator.Builder()
            .targetPosition(0f, 1.20f, 0f)
            .orbitHomePosition(0f, 1.35f, initCamZ)
            .orbitSpeed(0.008f, 0.008f)
            .fovDirection(Manipulator.Fov.VERTICAL)
            .fovDegrees(30f)
            .farPlane(50f)
            .panning(false)
            .viewport(initialWidthPx, initialHeightPx)
            .build(Manipulator.Mode.ORBIT)

        textureView = TextureView(context).apply {
            isOpaque = false
        }

        modelViewer = ModelViewer(
            textureView = textureView,
            engine = engine,
            uiHelper = uiHelper,
            manipulator = manipulator,
        ).apply {
            // 44.7846 mm focal length yields 30 deg vertical FOV on Filament's 24 mm sensor height
            cameraFocalLength = 44.7846f
            cameraNear = 0.1f
            cameraFar = 50f
            view.blendMode = View.BlendMode.TRANSLUCENT
            view.isPostProcessingEnabled = true
            renderer.clearOptions = renderer.clearOptions.apply {
                clear = true
                clearColor[0] = 0f
                clearColor[1] = 0f
                clearColor[2] = 0f
                clearColor[3] = 0f
            }
        }

        configureLights(engine, modelViewer).also { (cube, ibl) ->
            cubemapTexture = cube
            indirectLight = ibl
        }

        installTouchAndSurfaceListeners(context)
        choreographer.postFrameCallback(frameCallback)
    }

    fun loadGlbBuffer(buffer: ByteBuffer) {
        if (isDestroyed) return
        modelViewer.loadModelGlb(buffer)

        clipIndices.clear()
        clipDurations.clear()
        val animator = modelViewer.animator
        if (animator != null) {
            for (i in 0 until animator.animationCount) {
                val name = animator.getAnimationName(i)
                clipIndices[name] = i
                clipDurations[name] = animator.getAnimationDuration(i).coerceAtLeast(0.05f)
            }
        }
        mouthEntity = modelViewer.asset?.getFirstEntityByName(NODE_MOUTH) ?: 0

        // Apply initial Idle pose immediately so frame 0 starts in Idle
        applyAnimationFrame(0f)
    }

    fun setResumed(resumed: Boolean) {
        if (isDestroyed || isResumed == resumed) return
        isResumed = resumed
        lastFrameNanos = 0L
        if (resumed) {
            choreographer.postFrameCallback(frameCallback)
        } else {
            choreographer.removeFrameCallback(frameCallback)
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        choreographer.removeFrameCallback(frameCallback)
        textureView.setOnTouchListener(null)

        runCatching { modelViewer.destroyModel() }
        runCatching { modelViewer.scene.indirectLight = null }
        runCatching { engine.destroyIndirectLight(indirectLight) }
        runCatching { engine.destroyTexture(cubemapTexture) }
        runCatching { uiHelper.detach() }
        runCatching { engine.flushAndWait() }
        runCatching { engine.destroy() }
    }

    private fun applyAnimationFrame(dtSec: Float) {
        val animator = modelViewer.animator ?: return
        val frame = controller.step(
            dtSec = dtSec,
            rawVoiceEnergy = voiceEnergyProvider(),
            clipDurations = clipDurations,
        )
        val currIdx = clipIndices[frame.currentClip] ?: clipIndices[BabyRamStageController.CLIP_IDLE]
        if (currIdx != null) {
            animator.applyAnimation(currIdx, frame.currentTimeSec)
            val prevName = frame.prevClip
            val prevIdx = if (prevName != null) clipIndices[prevName] else null
            if (prevIdx != null && frame.crossFadeAlpha < 1f) {
                animator.applyCrossFade(prevIdx, frame.prevTimeSec, frame.crossFadeAlpha)
            }
            animator.updateBoneMatrices()
        }

        val targetMouthY = frame.mouthScaleY
        if (targetMouthY != null && mouthEntity != 0) {
            val tm = engine.transformManager
            val inst = tm.getInstance(mouthEntity)
            if (inst != 0) {
                tm.getTransform(inst, mouthMatrix)
                val currentScaleY = sqrt(
                    mouthMatrix[4] * mouthMatrix[4] +
                        mouthMatrix[5] * mouthMatrix[5] +
                        mouthMatrix[6] * mouthMatrix[6],
                ).coerceAtLeast(0.001f)
                val scaleMultiplier = targetMouthY / currentScaleY
                mouthMatrix[4] *= scaleMultiplier
                mouthMatrix[5] *= scaleMultiplier
                mouthMatrix[6] *= scaleMultiplier
                tm.setTransform(inst, mouthMatrix)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installTouchAndSurfaceListeners(context: Context) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        var downX = 0f
        var downY = 0f
        var downTimeMs = 0L
        var isDragging = false

        textureView.setOnTouchListener { view, event ->
            modelViewer.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    downTimeMs = event.eventTime
                    isDragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx > touchSlop || dy > touchSlop) {
                        isDragging = true
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val elapsedMs = event.eventTime - downTimeMs
                    if (!isDragging && elapsedMs < 360L && view.width > 0 && view.height > 0) {
                        val normX = (event.x / view.width.toFloat()).coerceIn(0f, 1f)
                        val normY = (event.y / view.height.toFloat()).coerceIn(0f, 1f)
                        val aspect = view.width.toFloat() / view.height.toFloat().coerceAtLeast(1f)
                        val zone = controller.triggerTouchTap(normX, normY, aspect)
                        onTapZoneCallback(zone)
                    }
                }
            }
            true
        }

        // Preserve non-opaque background when surface texture attaches
        val existingListener = textureView.surfaceTextureListener
        if (existingListener != null) {
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, w: Int, h: Int) {
                    textureView.isOpaque = false
                    existingListener.onSurfaceTextureAvailable(surface, w, h)
                }

                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, w: Int, h: Int) {
                    existingListener.onSurfaceTextureSizeChanged(surface, w, h)
                }

                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean =
                    existingListener.onSurfaceTextureDestroyed(surface)

                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                    existingListener.onSurfaceTextureUpdated(surface)
                }
            }
        }
    }

    companion object {
        private const val NODE_MOUTH = "Mouth"

        private fun configureLights(
            engine: Engine,
            modelViewer: ModelViewer,
        ): Pair<Texture, IndirectLight> {
            // Directional key light matching demo DirectionalLight(0xfff0d0, 1.8) at (2, 4, 5)
            val lm = engine.lightManager
            val lightInst = lm.getInstance(modelViewer.light)
            if (lightInst != 0) {
                val warmDir = Colors.toLinear(
                    Colors.RgbType.SRGB,
                    1.0f,
                    0xF0 / 255f,
                    0xD0 / 255f,
                )
                lm.setColor(lightInst, warmDir[0], warmDir[1], warmDir[2])
                lm.setIntensity(lightInst, 92_000f)
                val dx = -2.0f
                val dy = -2.8f
                val dz = -5.0f
                val len = sqrt(dx * dx + dy * dy + dz * dz)
                lm.setDirection(lightInst, dx / len, dy / len, dz / len)
                lm.setShadowCaster(lightInst, false)
            }

            // Warm hemisphere reflection cubemap for metallic ornaments & soft studio fill
            val cubemap = Texture.Builder()
                .width(1)
                .height(1)
                .levels(1)
                .format(Texture.InternalFormat.SRGB8_A8)
                .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
                .build(engine)

            for (face in Texture.CubemapFace.entries) {
                val rgba = when (face) {
                    Texture.CubemapFace.POSITIVE_Y -> byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFA.toByte(), 0xFF.toByte())
                    Texture.CubemapFace.NEGATIVE_Y -> byteArrayOf(0xB0.toByte(), 0x78.toByte(), 0x30.toByte(), 0xFF.toByte())
                    Texture.CubemapFace.NEGATIVE_Z -> byteArrayOf(0xEB.toByte(), 0xCD.toByte(), 0x91.toByte(), 0xFF.toByte())
                    else -> byteArrayOf(0xFF.toByte(), 0xF3.toByte(), 0xD2.toByte(), 0xFF.toByte())
                }
                val direct = ByteBuffer.allocateDirect(4).apply {
                    put(rgba)
                    rewind()
                }
                cubemap.setImage(
                    engine,
                    0,
                    0,
                    0,
                    face.ordinal,
                    1,
                    1,
                    1,
                    Texture.PixelBufferDescriptor(direct, Texture.Format.RGBA, Texture.Type.UBYTE),
                )
            }

            // 3 bands = 27 floats required by Filament IndirectLight spherical harmonics
            val irradianceSh = FloatArray(27).apply {
                this[0] = 0.84f
                this[1] = 0.74f
                this[2] = 0.56f
            }

            val ibl = IndirectLight.Builder()
                .irradiance(3, irradianceSh)
                .reflections(cubemap)
                .intensity(36_000f)
                .build(engine)

            modelViewer.scene.indirectLight = ibl
            return cubemap to ibl
        }
    }
}

private fun loadAssetDirectBuffer(context: Context, assetName: String): ByteBuffer {
    val bytes = context.assets.open(assetName).use { it.readBytes() }
    return ByteBuffer.allocateDirect(bytes.size).apply {
        put(bytes)
        rewind()
    }
}

private const val ASSET_BABY_RAM_GLB = "baby_ram.glb"

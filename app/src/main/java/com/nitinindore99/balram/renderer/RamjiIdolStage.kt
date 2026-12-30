package com.nitinindore99.balram.renderer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.Matrix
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.filament.ColorGrading
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Texture
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Manipulator
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import com.nitinindore99.balram.config.RamjiAppConfig
import com.nitinindore99.balram.rust.RustCoreBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin state machine coordinating character animations, 0.25s crossfades,
 * 6 rotating body zone reactions, double-tap/command devotional dance, lifelike idle blinking
 * & waves, plus 52-blendshape / Hindi-viseme / Mouth-Y lip-sync outputs.
 */
internal class BabyRamStageController {

    data class ProceduralPose(
        val offsetY: Float = 0f,
        val scaleX: Float = 1f,
        val scaleY: Float = 1f,
        val scaleZ: Float = 1f,
        val rotXDeg: Float = 0f,
        val rotYDeg: Float = 0f,
        val rotZDeg: Float = 0f,
    )

    data class FrameOutput(
        val currentClip: String,
        val currentTimeSec: Float,
        val prevClip: String?,
        val prevTimeSec: Float,
        val crossFadeAlpha: Float,
        val mouthScaleY: Float?,
        val blinkWeight: Float,
        val smileWeight: Float,
        val blushWeight: Float,
        val jawOpenWeight: Float,
        val visemeWave: Float,
        val proceduralPose: ProceduralPose,
    )

    private var lastTappedZone: BodyZone? = null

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
    var isDanceLocked: Boolean = false
        private set
    var smoothedVoiceEnergy: Float = 0f
        private set

    private var activeExpression: FacialExpressionPreset = FacialExpressionPreset.SMILE_WARM
    private val zoneCounters = mutableMapOf<BodyZone, Int>()
    private var danceCycleIndex: Int = 0
    private var idleGestureCycleIndex: Int = 0
    private var activeDanceClip: String = CLIP_DANCE
    private var availableClipNames: Set<String> = DEFAULT_CLIP_SET

    private var clockSec: Float = 0f
    private var nextIdleBlinkAtSec: Float = 2.8f
    private var nextIdleWaveAtSec: Float = 10.5f

    private var kotlinOwnsOneShotLifecycle: Boolean = false

    private val rustStageHandle: Long = if (RustCoreBridge.isNativeLoaded) {
        RustCoreBridge.nativeStageCreate()
    } else {
        0L
    }

    fun updateAvailableClips(names: Set<String>) {
        if (names.isNotEmpty()) {
            availableClipNames = names
        }
    }

    fun setDancing(dancing: Boolean) {
        if (rustStageHandle != 0L) {
            RustCoreBridge.nativeStageSetDancing(rustStageHandle, dancing)
        }
        if (isDanceLocked == dancing) return
        isDanceLocked = dancing
        if (dancing) {
            activeExpression = FacialExpressionPreset.HAPPY_CLAP
            val orderedDances = listOf(CLIP_DANCE, CLIP_DANCE_FOLK, CLIP_DANCE_BHAJAN)
            val chosen = orderedDances[danceCycleIndex % orderedDances.size]
            danceCycleIndex += 1
            activeDanceClip = CharacterHitZones.resolveBestClip(
                listOf(chosen, CLIP_DANCE, CLIP_DANCE_BHAJAN, CLIP_WAVE),
                availableClipNames,
            )
            startCrossFadeTo(activeDanceClip, loop = true, oneShot = false)
        } else if (!isOneShotPlaying) {
            val rest = restingClipFor(currentMood)
            activeExpression = defaultExpressionFor(currentMood)
            startCrossFadeTo(rest, loop = true, oneShot = false)
        }
    }

    fun setMood(mood: LordRamRenderer.Mood) {
        if (rustStageHandle != 0L) {
            RustCoreBridge.nativeStageSetMood(rustStageHandle, mood.ordinal)
        }
        if (currentMood == mood) return
        currentMood = mood
        if (isDanceLocked || isOneShotPlaying) {
            return
        }
        val target = restingClipFor(mood)
        activeExpression = defaultExpressionFor(mood)
        val shouldLoop = target != CLIP_NAMASTE
        if (currentClip != target) {
            startCrossFadeTo(target, loop = shouldLoop, oneShot = !shouldLoop)
        }
    }

    fun triggerBodyTap(
        normX: Float,
        normY: Float,
        aspect: Float,
    ): BodyTapEvent {
        val zone = CharacterHitZones.resolveBodyZone(normX, normY, aspect)
        val count = zoneCounters[zone] ?: 0
        // Ignore extra triggers until the active one-shot reaction finishes
        if (isOneShotPlaying || isDanceLocked) {
            val activeZone = lastTappedZone ?: zone
            val currentReaction = CharacterHitZones.pickRotatingReaction(
                activeZone,
                ((zoneCounters[activeZone] ?: 1) - 1).coerceAtLeast(0),
            )
            return BodyTapEvent(zone = activeZone, reaction = currentReaction)
        }
        zoneCounters[zone] = count + 1
        val reaction = CharacterHitZones.pickRotatingReaction(zone, count)

        isDanceLocked = false
        kotlinOwnsOneShotLifecycle = true
        lastTappedZone = zone
        activeExpression = reaction.expression
        val clip = CharacterHitZones.resolveBestClip(reaction.preferredClips, availableClipNames)
        startCrossFadeTo(clip, loop = false, oneShot = true)
        return BodyTapEvent(zone = zone, reaction = reaction)
    }

    /** Backwards-compatible helper preserved for unit tests and legacy callers. */
    fun triggerTouchTap(
        normX: Float,
        normY: Float,
        aspect: Float,
    ): LordRamRenderer.TouchZone {
        val event = triggerBodyTap(normX, normY, aspect)
        return CharacterHitZones.toLegacyTouchZone(event.zone)
    }

    private fun clipIdToName(id: Int): String {
        val preferred = when (id) {
            1 -> listOf(CLIP_LOOK_AROUND, CLIP_IDLE)
            2 -> listOf(CLIP_WAVE, CLIP_IDLE)
            3 -> listOf(CLIP_NOD, CLIP_IDLE)
            4 -> listOf(CLIP_TALK, CLIP_IDLE)
            5 -> listOf(CLIP_LAUGH, CLIP_DANCE, CLIP_IDLE)
            6 -> listOf(CLIP_BLESSING, CLIP_NAMASTE, CLIP_WAVE, CLIP_IDLE)
            7 -> listOf(CLIP_DANCE, CLIP_DANCE_BHAJAN, CLIP_WAVE)
            8 -> listOf(CLIP_DANCE_BHAJAN, CLIP_DANCE, CLIP_WAVE)
            9 -> listOf(CLIP_DANCE_FOLK, CLIP_DANCE, CLIP_WAVE)
            else -> listOf(CLIP_IDLE)
        }
        return CharacterHitZones.resolveBestClip(preferred, availableClipNames)
    }

    fun step(
        dtSec: Float,
        rawVoiceEnergy: Float,
        clipDurations: Map<String, Float>,
    ): FrameOutput {
        val dt = dtSec.coerceIn(0f, MAX_FRAME_STEP_SEC)
        clockSec += dt

        val currentDuration = (clipDurations[currentClip] ?: DEFAULT_CLIP_DURATION_SEC)
            .coerceAtLeast(MIN_CLIP_DURATION_SEC)

        if (kotlinOwnsOneShotLifecycle && !isOneShotPlaying && prevClip == null) {
            kotlinOwnsOneShotLifecycle = false
        }

        if (rustStageHandle != 0L && !kotlinOwnsOneShotLifecycle) {
            val packet = RustCoreBridge.nativeStageStep(rustStageHandle, dt, rawVoiceEnergy, currentDuration)
            if (packet.size >= 17) {
                val curClipName = clipIdToName(packet[0].toInt())
                val prevId = packet[2].toInt()
                val prevClipName = if (prevId >= 0) clipIdToName(prevId) else null
                currentClip = curClipName
                currentTimeSec = packet[1]
                prevClip = prevClipName
                prevTimeSec = packet[3]
                val mouthScale = if (packet[5] > 1.001f) packet[5] else null
                return FrameOutput(
                    currentClip = curClipName,
                    currentTimeSec = packet[1],
                    prevClip = prevClipName,
                    prevTimeSec = packet[3],
                    crossFadeAlpha = packet[4],
                    mouthScaleY = mouthScale,
                    blinkWeight = packet[6],
                    smileWeight = packet[7],
                    blushWeight = packet[8],
                    jawOpenWeight = packet[9],
                    visemeWave = (0.5f + 0.5f * sin(clockSec * 14f)) * rawVoiceEnergy.coerceIn(0f, 1f),
                    proceduralPose = ProceduralPose(
                        offsetY = packet[10],
                        rotXDeg = packet[11],
                        rotYDeg = packet[12],
                        rotZDeg = packet[13],
                        scaleX = packet[14],
                        scaleY = packet[15],
                        scaleZ = packet[16],
                    ),
                )
            }
        }

        currentTimeSec += dt
        if (currentLooping) {
            currentTimeSec %= currentDuration
            // Calm, unhurried idle gesture every 14.5s (no duplicate blink clip spam)
            if (!isDanceLocked && !isOneShotPlaying &&
                currentClip == CLIP_IDLE &&
                (currentMood == LordRamRenderer.Mood.IDLE || currentMood == LordRamRenderer.Mood.LISTENING) &&
                clockSec >= nextIdleWaveAtSec
            ) {
                nextIdleWaveAtSec = clockSec + 14.5f
                val idleOptions = listOf(CLIP_LOOK_AROUND, CLIP_WAVE, CLIP_NOD)
                val chosenIdle = idleOptions[idleGestureCycleIndex % idleOptions.size]
                idleGestureCycleIndex += 1
                val idleGesture = CharacterHitZones.resolveBestClip(
                    listOf(chosenIdle, CLIP_LOOK_AROUND, CLIP_WAVE, CLIP_IDLE),
                    availableClipNames,
                )
                if (idleGesture != CLIP_IDLE) {
                    activeExpression = FacialExpressionPreset.SMILE_WARM
                    startCrossFadeTo(idleGesture, loop = false, oneShot = true)
                }
            }
        } else if (currentTimeSec >= currentDuration) {
            val restClip = when {
                isDanceLocked -> activeDanceClip
                currentClip == CLIP_NAMASTE || currentClip == CLIP_FOOT_TOUCH -> CLIP_IDLE
                else -> restingClipFor(currentMood)
            }
            activeExpression = defaultExpressionFor(currentMood)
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

        val uNorm = (currentTimeSec / currentDuration).coerceIn(0f, 1f)
        val clipBlinkPulse = when (currentClip) {
            CLIP_BLINK -> abs(sin(uNorm * Math.PI * 2.0)).toFloat().coerceIn(0f, 1f)
            CLIP_SHY -> (0.35f * sin(uNorm * Math.PI)).toFloat().coerceIn(0f, 1f)
            CLIP_HEAD_TOUCH, CLIP_HEAD_TAP -> {
                if (uNorm in 0.15f..0.55f) sin(((uNorm - 0.15f) / 0.40f) * Math.PI).toFloat().coerceIn(0f, 1f) * 0.7f else 0f
            }
            else -> 0f
        }
        val blinkWeight = maxOf(computeBlinkWeight(), clipBlinkPulse)
        val smileWeight = when (activeExpression) {
            FacialExpressionPreset.GIGGLE, FacialExpressionPreset.HAPPY_CLAP -> 0.92f
            FacialExpressionPreset.SHY_SMILE, FacialExpressionPreset.SMILE_WARM -> 0.72f
            FacialExpressionPreset.REVERENT_BLESSING -> 0.52f
            else -> 0.35f
        }
        val blushWeight = when (activeExpression) {
            FacialExpressionPreset.SHY_SMILE -> 0.78f
            FacialExpressionPreset.GIGGLE -> 0.55f
            else -> 0.15f
        }
        val clipLaughJaw = when (currentClip) {
            CLIP_LAUGH, CLIP_TUMMY_TICKLE -> (0.45f + 0.35f * abs(sin(uNorm * Math.PI * 4.0)).toFloat()) *
                sin(uNorm * Math.PI).toFloat().coerceIn(0f, 1f)
            CLIP_JUMP -> 0.40f * sin(uNorm * Math.PI).toFloat().coerceIn(0f, 1f)
            else -> 0f
        }
        val voiceJaw = if (mouthActive) {
            (0.12f + smoothedVoiceEnergy * 0.85f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val jawOpenWeight = maxOf(voiceJaw, clipLaughJaw)
        val visemeWave = if (mouthActive) {
            (0.5f + 0.5f * sin(clockSec * 14.0f)) * smoothedVoiceEnergy
        } else {
            0f
        }
        val proceduralPose = computeProceduralPose(mouthActive = mouthActive)

        return FrameOutput(
            currentClip = currentClip,
            currentTimeSec = currentTimeSec,
            prevClip = prevClip,
            prevTimeSec = prevTimeSec,
            crossFadeAlpha = alpha,
            mouthScaleY = mouthScaleY,
            blinkWeight = blinkWeight,
            smileWeight = smileWeight,
            blushWeight = blushWeight,
            jawOpenWeight = jawOpenWeight,
            visemeWave = visemeWave,
            proceduralPose = proceduralPose,
        )
    }

    private fun computeProceduralPose(mouthActive: Boolean): ProceduralPose {
        if (isOneShotPlaying) {
            val t = currentTimeSec
            val progress = (t / 1.8f).coerceIn(0f, 1f)
            return when (lastTappedZone) {
                BodyZone.BELLY -> {
                    val bounce = abs(sin(t * 9.0f))
                    val squash = sin(t * 9.0f)
                    ProceduralPose(
                        offsetY = 0.11f * bounce,
                        scaleX = 1f - 0.045f * squash,
                        scaleY = 1f + 0.08f * squash,
                        scaleZ = 1f - 0.045f * squash,
                        rotZDeg = 7.0f * sin(t * 10.0f),
                    )
                }
                BodyZone.CROWN -> ProceduralPose(
                    offsetY = 0.045f * abs(sin(t * 5.0f)),
                    rotXDeg = -5.0f * sin(t * 4.0f),
                    rotYDeg = 12.0f * sin(t * 3.5f),
                    rotZDeg = 10.0f * sin(t * 5.5f),
                )
                BodyZone.HANDS -> {
                    val sway = sin(t * 7.0f)
                    ProceduralPose(
                        offsetY = 0.065f * abs(sway),
                        scaleX = 1f - 0.025f * sway,
                        scaleY = 1f + 0.045f * sway,
                        scaleZ = 1f - 0.025f * sway,
                        rotYDeg = 14.0f * sin(t * 5.0f),
                        rotZDeg = 9.0f * sway,
                    )
                }
                BodyZone.CHEEKS -> {
                    val wave = sin(t * 12.0f)
                    ProceduralPose(
                        offsetY = 0.03f * abs(sin(t * 8.0f)),
                        scaleX = 1f - 0.02f * wave,
                        scaleY = 1f + 0.03f * wave,
                        scaleZ = 1f - 0.02f * wave,
                        rotYDeg = 14.0f * sin(t * 6.0f),
                        rotZDeg = 11.0f * sin(t * 8.0f),
                    )
                }
                BodyZone.FEET -> {
                    val bow = sin(progress * 3.1415927f)
                    ProceduralPose(
                        offsetY = 0.025f * bow,
                        scaleX = 1f + 0.015f * bow,
                        scaleY = 1f - 0.03f * bow,
                        scaleZ = 1f + 0.015f * bow,
                        rotXDeg = 16.0f * bow,
                    )
                }
                BodyZone.HEAD, null -> ProceduralPose(
                    offsetY = 0.045f * sin(progress * 3.1415927f),
                    rotXDeg = 12.0f * sin(t * 4.5f),
                    rotYDeg = 5.0f * sin(t * 3.0f),
                )
            }
        }

        if (isDanceLocked) {
            val beat = sin(clockSec * 7.2f)
            val halfBeat = sin(clockSec * 3.6f)
            return ProceduralPose(
                offsetY = 0.09f * abs(beat),
                scaleX = 1f - 0.03f * beat,
                scaleY = 1f + 0.055f * beat,
                scaleZ = 1f - 0.03f * beat,
                rotXDeg = 5.0f * beat,
                rotYDeg = 22.0f * halfBeat,
                rotZDeg = 8.5f * halfBeat,
            )
        }

        if (mouthActive || currentMood == LordRamRenderer.Mood.SPEAKING) {
            val voicePulse = smoothedVoiceEnergy.coerceIn(0f, 1f)
            val talkWave = sin(clockSec * 11.0f)
            val nodWave = sin(clockSec * 6.5f)
            return ProceduralPose(
                offsetY = 0.015f * (0.5f + 0.5f * talkWave) + voicePulse * 0.045f,
                scaleX = 1f - voicePulse * 0.022f * talkWave,
                scaleY = 1f + voicePulse * (0.045f + 0.025f * talkWave),
                scaleZ = 1f + voicePulse * (0.02f - 0.015f * talkWave),
                rotXDeg = -3.0f * voicePulse + 3.8f * voicePulse * nodWave,
                rotYDeg = 4.5f * sin(clockSec * 2.4f),
                rotZDeg = 2.5f * voicePulse * sin(clockSec * 4.2f),
            )
        }

        return when (currentMood) {
            LordRamRenderer.Mood.LAUGHING -> {
                val hop = abs(sin(clockSec * 7.5f))
                val giggle = sin(clockSec * 15.0f)
                ProceduralPose(
                    offsetY = 0.055f * hop + 0.02f * smoothedVoiceEnergy,
                    scaleX = 1f - 0.025f * giggle,
                    scaleY = 1f + 0.04f * giggle,
                    scaleZ = 1f - 0.025f * giggle,
                    rotXDeg = -4.0f + 4.5f * giggle,
                    rotYDeg = 7.0f * sin(clockSec * 5.0f),
                    rotZDeg = 4.5f * sin(clockSec * 7.5f),
                )
            }
            LordRamRenderer.Mood.BLESSING -> {
                val glow = sin(clockSec * 2.8f)
                ProceduralPose(
                    offsetY = 0.04f + 0.018f * glow,
                    scaleX = 1f + 0.01f * glow,
                    scaleY = 1f + 0.015f * glow,
                    scaleZ = 1f + 0.01f * glow,
                    rotXDeg = 3.0f + 1.5f * sin(clockSec * 2.0f),
                    rotYDeg = 3.5f * sin(clockSec * 1.6f),
                )
            }
            LordRamRenderer.Mood.IDLE, LordRamRenderer.Mood.LISTENING, LordRamRenderer.Mood.SPEAKING -> {
                val breath = sin(clockSec * 2.2f)
                val sway = sin(clockSec * 1.15f)
                val tiltX = if (currentMood == LordRamRenderer.Mood.LISTENING) {
                    -3.5f + 1.0f * sin(clockSec * 2.6f)
                } else {
                    0.8f * sin(clockSec * 1.4f)
                }
                ProceduralPose(
                    offsetY = 0.012f * (0.5f + 0.5f * breath),
                    scaleX = 1f - 0.006f * breath,
                    scaleY = 1f + 0.014f * breath,
                    scaleZ = 1f - 0.006f * breath,
                    rotXDeg = tiltX,
                    rotYDeg = 2.8f * sway,
                    rotZDeg = 1.2f * sin(clockSec * 0.9f),
                )
            }
        }
    }

    private fun computeBlinkWeight(): Float {
        if (clockSec >= nextIdleBlinkAtSec + 0.24f) {
            nextIdleBlinkAtSec = clockSec + 4.6f
            return 0f
        }
        val elapsedSinceStart = clockSec - nextIdleBlinkAtSec
        if (elapsedSinceStart < 0f) return 0f
        val half = 0.12f
        val linear = if (elapsedSinceStart <= half) {
            (elapsedSinceStart / half).coerceIn(0f, 1f)
        } else {
            (1f - (elapsedSinceStart - half) / half).coerceIn(0f, 1f)
        }
        return linear * linear * (3f - 2f * linear)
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
        LordRamRenderer.Mood.SPEAKING -> CharacterHitZones.resolveBestClip(listOf(CLIP_TALK, CLIP_IDLE), availableClipNames)
        LordRamRenderer.Mood.LAUGHING -> CharacterHitZones.resolveBestClip(listOf(CLIP_LAUGH, CLIP_DANCE, CLIP_JUMP), availableClipNames)
        LordRamRenderer.Mood.BLESSING -> CharacterHitZones.resolveBestClip(listOf(CLIP_BLESSING, CLIP_NAMASTE, CLIP_WAVE), availableClipNames)
        LordRamRenderer.Mood.IDLE, LordRamRenderer.Mood.LISTENING -> CLIP_IDLE
    }

    private fun defaultExpressionFor(mood: LordRamRenderer.Mood): FacialExpressionPreset = when (mood) {
        LordRamRenderer.Mood.SPEAKING -> FacialExpressionPreset.SMILE_WARM
        LordRamRenderer.Mood.LAUGHING -> FacialExpressionPreset.GIGGLE
        LordRamRenderer.Mood.BLESSING -> FacialExpressionPreset.REVERENT_BLESSING
        LordRamRenderer.Mood.IDLE, LordRamRenderer.Mood.LISTENING -> FacialExpressionPreset.SMILE_WARM
    }

    companion object {
        const val CLIP_IDLE = "Idle"
        const val CLIP_LOOK_AROUND = "LookAround"
        const val CLIP_BLINK = "Blink"
        const val CLIP_WAVE = "Wave"
        const val CLIP_NAMASTE = "Namaste"
        const val CLIP_BLESSING = "Blessing"
        const val CLIP_CLAP = "Clap"
        const val CLIP_NOD = "Nod"
        const val CLIP_SHAKE_HEAD = "ShakeHead"
        const val CLIP_LAUGH = "Laugh"
        const val CLIP_SHY = "Shy"
        const val CLIP_TUMMY_TICKLE = "TummyTickle"
        const val CLIP_HEAD_TOUCH = "HeadTouch"
        const val CLIP_HEAD_TAP = "HeadTap"
        const val CLIP_FOOT_TOUCH = "FootTouch"
        const val CLIP_JUMP = "Jump"
        const val CLIP_SIT = "Sit"
        const val CLIP_TALK = "Talk"
        const val CLIP_DANCE = "Dance"
        const val CLIP_DANCE_FOLK = "DanceFolk"
        const val CLIP_DANCE_BHAJAN = "DanceBhajan"

        private val DEFAULT_CLIP_SET = setOf(
            CLIP_IDLE,
            CLIP_LOOK_AROUND,
            CLIP_BLINK,
            CLIP_WAVE,
            CLIP_NAMASTE,
            CLIP_BLESSING,
            CLIP_CLAP,
            CLIP_NOD,
            CLIP_SHAKE_HEAD,
            CLIP_LAUGH,
            CLIP_SHY,
            CLIP_TUMMY_TICKLE,
            CLIP_HEAD_TOUCH,
            CLIP_FOOT_TOUCH,
            CLIP_JUMP,
            CLIP_SIT,
            CLIP_TALK,
            CLIP_DANCE,
            CLIP_DANCE_FOLK,
            CLIP_DANCE_BHAJAN,
        )

        const val CROSSFADE_DURATION_SEC = 0.42f
        const val MOUTH_MAX_EXTRA_SCALE_Y = 3.0f

        private const val MAX_FRAME_STEP_SEC = 0.05f
        private const val DEFAULT_CLIP_DURATION_SEC = 1.5f
        private const val MIN_CLIP_DURATION_SEC = 0.05f
        private const val MOUTH_ATTACK_SPEED = 20f
        private const val MOUTH_RELEASE_SPEED = 11f
        private const val MOUTH_ACTIVE_THRESHOLD = 0.018f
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
 * Interactive offline 3D Bal Ram + Ayodhya Courtyard stage powered by Google Filament PBR.
 * Loads any custom Character GLB under assets/Character/ (falling back to placeholder baby_ram.glb)
 * plus 3D Environment/ayodhya_stage.glb, supports 52 ARKit blendshapes + visemes + Mouth node scaling,
 * 6 rotating body-collider zones, double-tap 15s devotional dance, and 3D orbit gestures.
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun RamjiIdolStage(
    mood: LordRamRenderer.Mood,
    voiceEnergy: Float,
    isDancing: Boolean = false,
    onBodyTap: (BodyTapEvent) -> Unit = {},
    onDoubleTapDance: () -> Unit = {},
    onTapZone: (LordRamRenderer.TouchZone) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val latestVoiceEnergy by rememberUpdatedState(voiceEnergy)
    val latestOnBodyTap by rememberUpdatedState(onBodyTap)
    val latestOnDoubleTapDance by rememberUpdatedState(onDoubleTapDance)
    val latestOnTapZone by rememberUpdatedState(onTapZone)
    val controller = remember { BabyRamStageController() }

    LaunchedEffect(mood) {
        controller.setMood(mood)
    }

    LaunchedEffect(isDancing) {
        controller.setDancing(isDancing)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Warm golden Ayodhya morning radiance backdrop behind 3D palace & character
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.50f, size.height * 0.32f)
            val radius = max(size.width, size.height) * 0.85f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF2BE),
                        Color(0xFFF6CB69),
                        Color(0xFFD68D26),
                        Color(0xFF9C5D11),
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
                onBodyTapCallback = { bodyTap ->
                    latestOnBodyTap(bodyTap)
                    latestOnTapZone(CharacterHitZones.toLegacyTouchZone(bodyTap.zone))
                },
                onDoubleTapCallback = { latestOnDoubleTapDance() },
            )
        }

        LaunchedEffect(stageHolder) {
            val (charPath, charBuf, envBuf) = withContext(Dispatchers.IO) {
                val resolvedPath = resolveCharacterAssetPath(context)
                val charBuffer = loadAssetDirectBuffer(context, resolvedPath)
                val stageBuffer = runCatching {
                    loadAssetDirectBuffer(context, RamjiAppConfig.ENVIRONMENT_STAGE_ASSET)
                }.getOrNull()
                Triple(resolvedPath, charBuffer, stageBuffer)
            }
            if (envBuf != null) {
                stageHolder.loadEnvironmentGlb(envBuf)
            }
            stageHolder.loadCharacterGlb(charBuf, charPath)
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

private data class MorphBinding(
    val entity: Int,
    val totalTargets: Int,
    val nameToIndex: Map<String, Int>,
)

private class FilamentStageHolder(
    context: Context,
    initialWidthPx: Int,
    initialHeightPx: Int,
    private val controller: BabyRamStageController,
    private val voiceEnergyProvider: () -> Float,
    private val onBodyTapCallback: (BodyTapEvent) -> Unit,
    private val onDoubleTapCallback: () -> Unit,
) {
    val textureView: TextureView

    private val engine: Engine
    private val uiHelper: UiHelper
    private val modelViewer: ModelViewer
    private val cubemapTexture: Texture
    private val indirectLight: IndirectLight
    private var colorGrading: ColorGrading? = null
    private val extraLightEntities = mutableListOf<Int>()

    // Dedicated loader for optional 3D Ayodhya Courtyard environment asset
    private var envMaterialProvider: UbershaderProvider? = null
    private var envAssetLoader: AssetLoader? = null
    private var envResourceLoader: ResourceLoader? = null
    private var envAsset: FilamentAsset? = null

    private val clipIndices = mutableMapOf<String, Int>()
    private val clipDurations = mutableMapOf<String, Float>()
    private var mouthEntity: Int = 0
    private val mouthMatrix = FloatArray(16)
    private var morphBindings: List<MorphBinding> = emptyList()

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
            isOpaque = true
        }

        val initAspect = (initialWidthPx.toFloat() / initialHeightPx.toFloat().coerceAtLeast(1f))
            .coerceAtLeast(0.3f)
        val initCamZ = max(5.6f, 3.55f / initAspect)
        val manipulator = Manipulator.Builder()
            .targetPosition(0f, 1.04f, 0f)
            .orbitHomePosition(0f, 2.25f, initCamZ)
            .orbitSpeed(0f, 0f)
            .fovDirection(Manipulator.Fov.VERTICAL)
            .fovDegrees(32f)
            .farPlane(28f)
            .panning(false)
            .viewport(initialWidthPx, initialHeightPx)
            .build(Manipulator.Mode.ORBIT)

        textureView = TextureView(context).apply {
            isOpaque = true
        }

        modelViewer = ModelViewer(
            textureView = textureView,
            engine = engine,
            uiHelper = uiHelper,
            manipulator = manipulator,
        ).apply {
            cameraFocalLength = 42.0f
            cameraNear = 0.25f
            cameraFar = 28f
            view.blendMode = View.BlendMode.OPAQUE
            view.isPostProcessingEnabled = true
            view.renderQuality = View.RenderQuality().apply {
                hdrColorBuffer = View.QualityLevel.MEDIUM
            }
            view.setShadowingEnabled(false)
            view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply {
                enabled = false
            }
            view.antiAliasing = View.AntiAliasing.FXAA
            view.dithering = View.Dithering.NONE
            view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
                enabled = false
            }
            view.bloomOptions = View.BloomOptions().apply {
                enabled = false
            }
            colorGrading = ColorGrading.Builder()
                .quality(ColorGrading.QualityLevel.MEDIUM)
                .toneMapper(ToneMapper.ACES())
                .contrast(1.04f)
                .vibrance(1.06f)
                .saturation(1.03f)
                .build(engine).also { cg ->
                    view.colorGrading = cg
                }
            renderer.clearOptions = renderer.clearOptions.apply {
                clear = true
                clearColor[0] = 0.95f
                clearColor[1] = 0.78f
                clearColor[2] = 0.52f
                clearColor[3] = 1.0f
            }
        }

        configureLights(engine, modelViewer, extraLightEntities).also { (cube, ibl) ->
            cubemapTexture = cube
            indirectLight = ibl
        }

        installTouchAndSurfaceListeners()
        choreographer.postFrameCallback(frameCallback)
    }

    fun loadEnvironmentGlb(buffer: ByteBuffer) {
        if (isDestroyed) return
        runCatching {
            val matProvider = UbershaderProvider(engine)
            val loader = AssetLoader(engine, matProvider, EntityManager.get())
            val resLoader = ResourceLoader(engine, true)
            val asset = loader.createAsset(buffer)
            if (asset != null) {
                resLoader.loadResources(asset)
                asset.releaseSourceData()
                // Scale Ayodhya courtyard uniformly (~1.82x) so the marble lotus dais and Torana arch
                // proportionally frame 2.02 m Bal Ram while keeping the dais top flush at y ≈ 0.
                val tm = engine.transformManager
                val rootInst = tm.getInstance(asset.root)
                if (rootInst != 0) {
                    val s = STAGE_WORLD_SCALE
                    tm.setTransform(
                        rootInst,
                        floatArrayOf(
                            s, 0f, 0f, 0f,
                            0f, s, 0f, 0f,
                            0f, 0f, s, 0f,
                            0f, 0f, 0f, 1f,
                        ),
                    )
                }
                val rm = engine.renderableManager
                for (entity in asset.renderableEntities) {
                    if (rm.hasComponent(entity)) {
                        val inst = rm.getInstance(entity)
                        if (inst != 0) {
                            // Environment receives Bal Ram's shadow on the lotus floor without casting
                            // sky-dome shadows across the shadow map frustum (prevents shadow flicker).
                            rm.setReceiveShadows(inst, true)
                            rm.setCastShadows(inst, false)
                            rm.setScreenSpaceContactShadows(inst, false)
                        }
                    }
                }
                modelViewer.scene.addEntities(asset.entities)
                envMaterialProvider = matProvider
                envAssetLoader = loader
                envResourceLoader = resLoader
                envAsset = asset
            } else {
                resLoader.destroy()
                loader.destroy()
                matProvider.destroy()
            }
        }
    }

    private val rootTransformMatrix = FloatArray(16)
    private var characterBaseScale: Float = 1f
    private var characterBaseTx: Float = 0f
    private var characterBaseTy: Float = 0f
    private var characterBaseTz: Float = 0f

    fun loadCharacterGlb(buffer: ByteBuffer, @Suppress("UNUSED_PARAMETER") assetPath: String) {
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
        controller.updateAvailableClips(clipIndices.keys)

        val asset = modelViewer.asset
        if (asset != null) {
            val box = asset.boundingBox
            val cx = box.center[0]
            val cz = box.center[2]
            val minY = box.center[1] - box.halfExtent[1]
            val height = (box.halfExtent[1] * 2f).coerceAtLeast(0.01f)
            val targetHeightMeters = 2.02f
            characterBaseScale = targetHeightMeters / height
            characterBaseTx = -cx
            // Stand soles cleanly on the marble dais & soft contact shadow (dais top at y = -0.0036)
            characterBaseTy = -minY + 0.001f
            characterBaseTz = -cz

            val rm = engine.renderableManager
            for (entity in asset.renderableEntities) {
                if (rm.hasComponent(entity)) {
                    val inst = rm.getInstance(entity)
                    if (inst != 0) {
                        rm.setCastShadows(inst, true)
                        rm.setReceiveShadows(inst, false)
                        rm.setScreenSpaceContactShadows(inst, false)
                    }
                }
            }
        } else {
            characterBaseScale = 1f
            characterBaseTx = 0f
            characterBaseTy = 0f
            characterBaseTz = 0f
        }
        mouthEntity = asset?.getFirstEntityByName(NODE_MOUTH) ?: 0
        morphBindings = if (asset != null) discoverMorphBindings(engine, asset) else emptyList()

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
        envAsset?.let { stage ->
            runCatching { modelViewer.scene.removeEntities(stage.entities) }
            runCatching { envAssetLoader?.destroyAsset(stage) }
        }
        envAsset = null
        runCatching { envResourceLoader?.destroy() }
        runCatching { envAssetLoader?.destroy() }
        runCatching { envMaterialProvider?.destroyMaterials() }
        runCatching { envMaterialProvider?.destroy() }

        for (lightEntity in extraLightEntities) {
            runCatching { modelViewer.scene.removeEntity(lightEntity) }
            runCatching { engine.destroyEntity(lightEntity) }
            runCatching { EntityManager.get().destroy(lightEntity) }
        }
        extraLightEntities.clear()
        colorGrading?.let { cg ->
            runCatching { modelViewer.view.colorGrading = null }
            runCatching { engine.destroyColorGrading(cg) }
        }
        colorGrading = null

        runCatching { modelViewer.scene.indirectLight = null }
        runCatching { engine.destroyIndirectLight(indirectLight) }
        runCatching { engine.destroyTexture(cubemapTexture) }
        runCatching { uiHelper.detach() }
        runCatching { engine.flushAndWait() }
        runCatching { engine.destroy() }
    }

    private fun applyAnimationFrame(dtSec: Float) {
        val asset = modelViewer.asset ?: return
        val frame = controller.step(
            dtSec = dtSec,
            rawVoiceEnergy = voiceEnergyProvider(),
            clipDurations = clipDurations,
        )
        val pose = if (clipIndices.isEmpty()) {
            frame.proceduralPose
        } else {
            BabyRamStageController.ProceduralPose()
        }
        val tm = engine.transformManager
        val rootInstance = tm.getInstance(asset.root)
        if (rootInstance != 0) {
            Matrix.setIdentityM(rootTransformMatrix, 0)
            Matrix.translateM(rootTransformMatrix, 0, 0f, pose.offsetY, 0f)
            Matrix.rotateM(rootTransformMatrix, 0, pose.rotYDeg, 0f, 1f, 0f)
            Matrix.rotateM(rootTransformMatrix, 0, pose.rotZDeg, 0f, 0f, 1f)
            Matrix.rotateM(rootTransformMatrix, 0, pose.rotXDeg, 1f, 0f, 0f)
            Matrix.scaleM(
                rootTransformMatrix,
                0,
                characterBaseScale * pose.scaleX,
                characterBaseScale * pose.scaleY,
                characterBaseScale * pose.scaleZ,
            )
            Matrix.translateM(
                rootTransformMatrix,
                0,
                characterBaseTx,
                characterBaseTy,
                characterBaseTz,
            )
            tm.setTransform(rootInstance, rootTransformMatrix)
        }
        val animator = modelViewer.animator ?: return
        val currIdx = clipIndices[frame.currentClip] ?: clipIndices[BabyRamStageController.CLIP_IDLE]
        if (currIdx != null) {
            animator.applyAnimation(currIdx, frame.currentTimeSec)
            val prevName = frame.prevClip
            val prevIdx = if (prevName != null) clipIndices[prevName] else null
            if (prevIdx != null && frame.crossFadeAlpha < 1f) {
                val a = frame.crossFadeAlpha.coerceIn(0f, 1f)
                val easedAlpha = a * a * (3f - 2f * a)
                animator.applyCrossFade(prevIdx, frame.prevTimeSec, easedAlpha)
            }
            animator.updateBoneMatrices()
        }

        // Drive only verified non-distorting face morphs (eye blinks + clean vertical lip opening)
        if (morphBindings.isNotEmpty()) {
            applyMorphTargets(frame)
        }

        // Fallback node-scale lip-sync on "Mouth" node for lightweight GLB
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

    private fun applyMorphTargets(frame: BabyRamStageController.FrameOutput) {
        val rm = engine.renderableManager
        for (binding in morphBindings) {
            if (!rm.hasComponent(binding.entity)) continue
            val inst = rm.getInstance(binding.entity)
            if (inst == 0 || binding.totalTargets <= 0) continue

            // All other targets remain strictly 0f to prevent cheek/lip distortion
            val weights = FloatArray(binding.totalTargets)
            fun setIfPresent(name: String, weight: Float) {
                val idx = binding.nameToIndex[name.lowercase()] ?: return
                if (idx in weights.indices) {
                    weights[idx] = weight.coerceIn(0f, 1f)
                }
            }

            setIfPresent("eyeBlinkLeft", frame.blinkWeight)
            setIfPresent("eyeBlinkRight", frame.blinkWeight)
            setIfPresent("jawOpen", frame.jawOpenWeight)
            rm.setMorphWeights(inst, weights, 0)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installTouchAndSurfaceListeners() {
        // Touch reactions & camera panning remain disabled; keep ModelViewer's SurfaceTextureListener intact.
        textureView.setOnTouchListener(null)
    }

    companion object {
        private const val NODE_MOUTH = "Mouth"
        private const val STAGE_WORLD_SCALE = 1.82f

        private fun discoverMorphBindings(engine: Engine, asset: FilamentAsset): List<MorphBinding> {
            val rm = engine.renderableManager
            val bindings = mutableListOf<MorphBinding>()
            for (entity in asset.renderableEntities) {
                if (!rm.hasComponent(entity)) continue
                val inst = rm.getInstance(entity)
                if (inst == 0) continue
                val count = rm.getMorphTargetCount(inst)
                if (count <= 0) continue
                val names = runCatching { asset.getMorphTargetNames(entity) }.getOrNull().orEmpty()
                val map = buildMap {
                    names.forEachIndexed { idx, rawName ->
                        if (!rawName.isNullOrBlank()) {
                            put(rawName.lowercase().trim(), idx)
                        }
                    }
                }
                bindings.add(MorphBinding(entity = entity, totalTargets = count, nameToIndex = map))
            }
            return bindings
        }

        private fun configureLights(
            engine: Engine,
            modelViewer: ModelViewer,
            extraLightsOut: MutableList<Int>,
        ): Pair<Texture, IndirectLight> {
            val lm = engine.lightManager
            val lightInst = lm.getInstance(modelViewer.light)
            if (lightInst != 0) {
                val warmDir = Colors.toLinear(
                    Colors.RgbType.SRGB,
                    1.0f,
                    0xF2 / 255f,
                    0xD6 / 255f,
                )
                lm.setColor(lightInst, warmDir[0], warmDir[1], warmDir[2])
                lm.setIntensity(lightInst, 98_000f)
                val dx = -0.34f
                val dy = -0.68f
                val dz = -0.65f
                val len = sqrt(dx * dx + dy * dy + dz * dz)
                lm.setDirection(lightInst, dx / len, dy / len, dz / len)
                lm.setShadowCaster(lightInst, true)
            }

            // Cool dawn sky rim light highlighting hair, crown filigree, and shoulders
            val rimEntity = EntityManager.get().create()
            val coolSky = Colors.toLinear(Colors.RgbType.SRGB, 0.78f, 0.88f, 1.0f)
            val rx = 0.56f; val ry = -0.44f; val rz = 0.70f
            val rLen = sqrt(rx * rx + ry * ry + rz * rz)
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(coolSky[0], coolSky[1], coolSky[2])
                .intensity(28_000f)
                .direction(rx / rLen, ry / rLen, rz / rLen)
                .castShadows(false)
                .build(engine, rimEntity)
            modelViewer.scene.addEntity(rimEntity)
            extraLightsOut.add(rimEntity)

            // Warm courtyard oil-diya upward bounce lighting gently illuminating Bal Ram's smiling face
            val diyaEntity = EntityManager.get().create()
            val diyaGold = Colors.toLinear(Colors.RgbType.SRGB, 1.0f, 0.82f, 0.54f)
            LightManager.Builder(LightManager.Type.POINT)
                .color(diyaGold[0], diyaGold[1], diyaGold[2])
                .intensity(22_000f)
                .position(0.0f, 0.95f, 2.05f)
                .falloff(9.5f)
                .castShadows(false)
                .build(engine, diyaEntity)
            modelViewer.scene.addEntity(diyaEntity)
            extraLightsOut.add(diyaEntity)

            // 32x32 golden-hour Ayodhya courtyard environment cubemap for lush PBR reflections on gold/marble
            val faceSize = 32
            val cubemap = Texture.Builder()
                .width(faceSize)
                .height(faceSize)
                .levels(1)
                .format(Texture.InternalFormat.SRGB8_A8)
                .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
                .build(engine)

            val faceBytes = ByteArray(faceSize * faceSize * 4)
            for (face in Texture.CubemapFace.entries) {
                var p = 0
                for (py in 0 until faceSize) {
                    val v = 1f - 2f * ((py + 0.5f) / faceSize)
                    for (px in 0 until faceSize) {
                        val u = 2f * ((px + 0.5f) / faceSize) - 1f
                        val (vx, vy, vz) = when (face) {
                            Texture.CubemapFace.POSITIVE_X -> Triple(1f, v, -u)
                            Texture.CubemapFace.NEGATIVE_X -> Triple(-1f, v, u)
                            Texture.CubemapFace.POSITIVE_Y -> Triple(u, 1f, -v)
                            Texture.CubemapFace.NEGATIVE_Y -> Triple(u, -1f, v)
                            Texture.CubemapFace.POSITIVE_Z -> Triple(u, v, 1f)
                            Texture.CubemapFace.NEGATIVE_Z -> Triple(-u, v, -1f)
                        }
                        val invL = 1f / sqrt(vx * vx + vy * vy + vz * vz)
                        val nx = vx * invL
                        val ny = vy * invL
                        val nz = vz * invL

                        // Upper sky dome (dawn sapphire -> peach horizon) vs sunlit sandstone/marble courtyard ground
                        var r: Float
                        var g: Float
                        var b: Float
                        if (ny >= 0f) {
                            val horizon = (1f - ny).let { it * it }
                            r = 0.44f + 0.54f * horizon
                            g = 0.62f + 0.24f * horizon
                            b = 0.88f - 0.34f * horizon
                            // Warm golden morning sun glow toward +Z/+X upper quadrant
                            val sunDot = max(0f, nx * 0.35f + ny * 0.55f + nz * 0.75f)
                            val sunGlow = exp((-3.0f * (1f - sunDot)).toDouble()).toFloat() * 0.38f
                            r = (r + sunGlow).coerceIn(0f, 1f)
                            g = (g + sunGlow * 0.85f).coerceIn(0f, 1f)
                            b = (b + sunGlow * 0.45f).coerceIn(0f, 1f)
                        } else {
                            val gMix = (-ny).coerceIn(0f, 1f)
                            r = 0.88f - 0.24f * gMix
                            g = 0.72f - 0.25f * gMix
                            b = 0.50f - 0.22f * gMix
                        }
                        faceBytes[p++] = (r * 255f).toInt().coerceIn(0, 255).toByte()
                        faceBytes[p++] = (g * 255f).toInt().coerceIn(0, 255).toByte()
                        faceBytes[p++] = (b * 255f).toInt().coerceIn(0, 255).toByte()
                        faceBytes[p++] = 0xFF.toByte()
                    }
                }
                val direct = ByteBuffer.allocateDirect(faceBytes.size).apply {
                    put(faceBytes)
                    rewind()
                }
                cubemap.setImage(
                    engine,
                    0,
                    0,
                    0,
                    face.ordinal,
                    faceSize,
                    faceSize,
                    1,
                    Texture.PixelBufferDescriptor(direct, Texture.Format.RGBA, Texture.Type.UBYTE),
                )
            }

            // Directional 3-band spherical harmonic irradiance (L0 warm ambient + L1 sky-vs-ground bounce)
            val irradianceSh = FloatArray(27).apply {
                this[0] = 0.84f; this[1] = 0.76f; this[2] = 0.64f  // L00 uniform warmth
                this[3] = 0.14f; this[4] = 0.10f; this[5] = 0.05f  // L1-1 vertical sky/ground gradient
                this[6] = 0.10f; this[7] = 0.12f; this[8] = 0.16f  // L10 cool sky tint
            }

            val ibl = IndirectLight.Builder()
                .irradiance(3, irradianceSh)
                .reflections(cubemap)
                .intensity(42_000f)
                .build(engine)

            modelViewer.scene.indirectLight = ibl
            return cubemap to ibl
        }
    }
}

internal fun resolveCharacterAssetPath(context: Context): String {
    val entries = runCatching {
        context.assets.list(RamjiAppConfig.CHARACTER_ASSETS_DIR)
    }.getOrNull().orEmpty()
    if (entries.any { it.equals("ramji_mobile.glb", ignoreCase = true) }) {
        return RamjiAppConfig.MOBILE_CHARACTER_ASSET
    }
    val preferredCustom = entries
        .filter {
            it.endsWith(".glb", ignoreCase = true) &&
                !it.equals("ramji_original.glb", ignoreCase = true) &&
                !it.equals("baby_ram.glb", ignoreCase = true)
        }
        .sorted()
        .firstOrNull()
    if (preferredCustom != null) {
        return "${RamjiAppConfig.CHARACTER_ASSETS_DIR}/$preferredCustom"
    }
    val legacyEntries = runCatching {
        context.assets.list("Character")
    }.getOrNull().orEmpty()
    return if (legacyEntries.any { it.equals("baby_ram.glb", ignoreCase = true) }) {
        RamjiAppConfig.FALLBACK_CHARACTER_ASSET
    } else {
        RamjiAppConfig.MOBILE_CHARACTER_ASSET
    }
}

private fun loadAssetDirectBuffer(context: Context, assetPath: String): ByteBuffer {
    val bytes = context.assets.open(assetPath).use { it.readBytes() }
    return ByteBuffer.allocateDirect(bytes.size).apply {
        put(bytes)
        rewind()
    }
}

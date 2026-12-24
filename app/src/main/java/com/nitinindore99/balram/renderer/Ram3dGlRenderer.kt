package com.nitinindore99.balram.renderer

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hardware-accelerated OpenGL ES 2.0 3D renderer for the interactive Ramji Idol.
 * Builds smooth procedural 3D meshes (lotus pedestal, peetambari torso, celestial blue face,
 * blinking eyelids, voice-reactive 3D mouth, golden mukut with peacock feather, kodanda bow,
 * rotating prabhamandal halo, and orbiting sparkles) lit by Blinn-Phong + golden rim lighting.
 */
class Ram3dGlRenderer : GLSurfaceView.Renderer {

    @Volatile
    var mood: LordRamRenderer.Mood = LordRamRenderer.Mood.IDLE

    @Volatile
    var voiceEnergy: Float = 0f

    @Volatile
    var dragYawDeg: Float = 0f

    @Volatile
    var dragPitchDeg: Float = 0f

    private var smoothYawDeg = 0f
    private var smoothPitchDeg = 0f
    private var smoothEnergy = 0f
    private var startTimeNs = System.nanoTime()

    private var program = 0
    private var aPositionLoc = 0
    private var aNormalLoc = 0
    private var uMvpMatrixLoc = 0
    private var uModelMatrixLoc = 0
    private var uColorLoc = 0
    private var uLightDirLoc = 0
    private var uViewPosLoc = 0
    private var uSpecParamsLoc = 0
    private var uRimColorLoc = 0

    // Pre-allocated scratch matrices (zero per-frame heap churn in onDrawFrame)
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val rootMatrix = FloatArray(16)
    private val headMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    private lateinit var meshes: RamMeshSet

    override fun onSurfaceCreated(unused: GL10?, config: EGLConfig?) {
        // Warm translucent clear so royal saffron-gold background shows around pedestal
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPositionLoc = GLES20.glGetAttribLocation(program, "aPosition")
        aNormalLoc = GLES20.glGetAttribLocation(program, "aNormal")
        uMvpMatrixLoc = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uModelMatrixLoc = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uColorLoc = GLES20.glGetUniformLocation(program, "uColor")
        uLightDirLoc = GLES20.glGetUniformLocation(program, "uLightDir")
        uViewPosLoc = GLES20.glGetUniformLocation(program, "uViewPos")
        uSpecParamsLoc = GLES20.glGetUniformLocation(program, "uSpecParams")
        uRimColorLoc = GLES20.glGetUniformLocation(program, "uRimColor")

        meshes = buildRamMeshSet()
        startTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(unused: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 36f, aspect, 0.5f, 20f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 0.22f, 4.15f,
            0f, 0.08f, 0f,
            0f, 1f, 0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(unused: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (program == 0) return

        val t = (System.nanoTime() - startTimeNs) / 1_000_000_000f
        val curMood = mood
        val targetEnergy = voiceEnergy.coerceIn(0f, 1f)
        smoothEnergy += (targetEnergy - smoothEnergy) * 0.28f

        smoothYawDeg += (dragYawDeg - smoothYawDeg) * 0.16f
        smoothPitchDeg += (dragPitchDeg - smoothPitchDeg) * 0.16f

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uLightDirLoc, 0.36f, 0.65f, 0.67f)
        GLES20.glUniform3f(uViewPosLoc, 0f, 0.22f, 4.15f)
        GLES20.glUniform3f(uRimColorLoc, 1.0f, 0.84f, 0.36f)

        val idleYaw = when (curMood) {
            LordRamRenderer.Mood.LISTENING -> sin(t * 2.1f) * 6.5f
            LordRamRenderer.Mood.SPEAKING -> sin(t * 3.4f) * (4f + 6f * smoothEnergy)
            LordRamRenderer.Mood.LAUGHING -> sin(t * 9.5f) * 10f
            LordRamRenderer.Mood.BLESSING -> sin(t * 1.8f) * 4f
            LordRamRenderer.Mood.IDLE -> sin(t * 1.2f) * 5.5f
        }
        val laughBounce = if (curMood == LordRamRenderer.Mood.LAUGHING) abs(sin(t * 11.5f)) * 0.08f else 0f
        val breathe = sin(t * 2.3f) * 0.015f

        Matrix.setIdentityM(rootMatrix, 0)
        Matrix.translateM(rootMatrix, 0, 0f, -0.05f + breathe + laughBounce, 0f)
        Matrix.rotateM(rootMatrix, 0, (smoothYawDeg + idleYaw).coerceIn(-55f, 55f), 0f, 1f, 0f)
        Matrix.rotateM(rootMatrix, 0, smoothPitchDeg.coerceIn(-22f, 22f), 1f, 0f, 0f)

        drawPedestalAndLotus(t)
        drawHaloAndSparkles(t, curMood)
        drawTorsoAndAttire(t, curMood)
        drawHeadAndCrown(t, curMood)
    }

    private fun drawPedestalAndLotus(t: Float) {
        // Temple gold marble base
        drawPart(
            meshes.plinth,
            rootMatrix,
            0f, -0.98f, 0f,
            1f, 1f, 1f,
            0.96f, 0.78f, 0.30f,
            shininess = 48f, spec = 0.75f,
        )
        drawPart(
            meshes.innerCushion,
            rootMatrix,
            0f, -0.82f, 0f,
            1f, 1f, 1f,
            0.96f, 0.45f, 0.22f,
            shininess = 18f, spec = 0.22f,
        )

        // Two radial tiers of 3D sculpted pink-gold lotus petals
        val outerCount = 10
        for (i in 0 until outerCount) {
            val angle = i * (360f / outerCount) + sin(t * 0.8f) * 2f
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.multiplyMM(tempMatrix, 0, rootMatrix, 0, identityAt(0f, -0.88f, 0f), 0)
            Matrix.rotateM(tempMatrix, 0, angle, 0f, 1f, 0f)
            Matrix.translateM(tempMatrix, 0, 0f, 0f, 0.62f)
            Matrix.rotateM(tempMatrix, 0, 56f, 1f, 0f, 0f)
            drawRaw(
                meshes.petal,
                tempMatrix,
                0.99f, 0.56f, 0.68f,
                shininess = 26f, spec = 0.36f,
            )
        }
        val innerCount = 8
        for (i in 0 until innerCount) {
            val angle = i * (360f / innerCount) + 22.5f
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.multiplyMM(tempMatrix, 0, rootMatrix, 0, identityAt(0f, -0.81f, 0f), 0)
            Matrix.rotateM(tempMatrix, 0, angle, 0f, 1f, 0f)
            Matrix.translateM(tempMatrix, 0, 0f, 0f, 0.50f)
            Matrix.rotateM(tempMatrix, 0, 36f, 1f, 0f, 0f)
            drawRaw(
                meshes.petal,
                tempMatrix,
                1.0f, 0.72f, 0.78f,
                shininess = 28f, spec = 0.40f,
            )
        }
    }

    private fun drawHaloAndSparkles(t: Float, curMood: LordRamRenderer.Mood) {
        val pulse = 1f + smoothEnergy * 0.09f + if (curMood == LordRamRenderer.Mood.BLESSING) 0.08f else 0f
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.multiplyMM(tempMatrix, 0, rootMatrix, 0, identityAt(0f, 0.36f, -0.34f), 0)
        Matrix.rotateM(tempMatrix, 0, t * 24f, 0f, 0f, 1f)
        Matrix.scaleM(tempMatrix, 0, pulse, pulse, 1f)
        drawRaw(meshes.haloRing, tempMatrix, 1.0f, 0.80f, 0.22f, shininess = 64f, spec = 0.90f)

        val rayCount = 12
        for (i in 0 until rayCount) {
            val angle = i * (360f / rayCount) + t * 24f
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.multiplyMM(tempMatrix, 0, rootMatrix, 0, identityAt(0f, 0.36f, -0.36f), 0)
            Matrix.rotateM(tempMatrix, 0, angle, 0f, 0f, 1f)
            Matrix.translateM(tempMatrix, 0, 0f, 0.74f * pulse, 0f)
            drawRaw(meshes.haloGem, tempMatrix, 1.0f, 0.88f, 0.38f, shininess = 64f, spec = 0.90f)
        }

        // Orbiting 3D golden stars / sparkles
        val sparkleBoost = if (curMood == LordRamRenderer.Mood.LAUGHING || curMood == LordRamRenderer.Mood.BLESSING) 1.35f else 1f
        for (i in 0 until 6) {
            val orbitAngle = t * (0.9f + i * 0.14f) + i * 1.05f
            val r = (0.92f + 0.12f * sin(t * 2f + i)) * sparkleBoost
            val sx = cos(orbitAngle) * r
            val sz = sin(orbitAngle) * r * 0.7f
            val sy = -0.25f + i * 0.24f + sin(t * 2.7f + i) * 0.08f
            val sScale = (0.75f + 0.35f * sin(t * 4f + i)) * sparkleBoost
            drawPart(
                meshes.sparkle,
                rootMatrix,
                sx, sy, sz,
                sScale, sScale, sScale,
                1.0f, 0.88f, 0.32f,
                shininess = 80f, spec = 1.0f,
            )
        }
    }

    private fun drawTorsoAndAttire(t: Float, curMood: LordRamRenderer.Mood) {
        // Seated golden peetambari dhoti lower body
        drawPart(
            meshes.dhotiBase,
            rootMatrix,
            0f, -0.62f, 0.02f,
            1f, 1f, 1f,
            0.99f, 0.64f, 0.14f,
            shininess = 24f, spec = 0.30f,
        )
        // Crossed cute knees/feet tucked on lotus
        drawPart(meshes.sphere, rootMatrix, -0.26f, -0.73f, 0.28f, 0.18f, 0.10f, 0.16f, 0.44f, 0.74f, 0.96f, 22f, 0.28f)
        drawPart(meshes.sphere, rootMatrix, 0.26f, -0.73f, 0.28f, 0.18f, 0.10f, 0.16f, 0.44f, 0.74f, 0.96f, 22f, 0.28f)

        // Celestial soft-blue upper torso
        drawPart(
            meshes.torso,
            rootMatrix,
            0f, -0.28f, 0f,
            1f, 1f, 1f,
            0.46f, 0.76f, 0.97f,
            shininess = 24f, spec = 0.32f,
        )

        // Saffron angavastram sash draped across chest
        drawPart(
            meshes.sash,
            rootMatrix,
            -0.02f, -0.28f, 0.02f,
            1f, 1f, 1f,
            0.98f, 0.42f, 0.12f,
            shininess = 20f, spec = 0.24f,
        )

        // Golden waist belt (Kamarbandh) & pearl necklace + Kaustubha ruby pendant
        drawPart(meshes.beltRing, rootMatrix, 0f, -0.50f, 0.01f, 1f, 1f, 1f, 0.98f, 0.80f, 0.25f, 56f, 0.85f)
        drawPart(meshes.garlandRing, rootMatrix, 0f, -0.14f, 0.04f, 1f, 1f, 1f, 1.0f, 0.84f, 0.32f, 56f, 0.80f)
        drawPart(meshes.sphere, rootMatrix, 0f, -0.23f, 0.33f, 0.055f, 0.065f, 0.04f, 0.90f, 0.14f, 0.28f, 80f, 1.0f)

        // Left arm (holding golden Kodanda Bow)
        drawPart(
            meshes.arm,
            rootMatrix,
            -0.38f, -0.26f, 0.08f,
            1f, 1f, 1f,
            0.45f, 0.75f, 0.96f,
            shininess = 24f, spec = 0.30f,
            rotZ = 24f,
        )
        drawPart(meshes.sphere, rootMatrix, -0.49f, -0.34f, 0.22f, 0.085f, 0.085f, 0.085f, 0.48f, 0.78f, 0.98f, 24f, 0.32f)
        drawPart(meshes.sphere, rootMatrix, -0.44f, -0.30f, 0.18f, 0.095f, 0.032f, 0.095f, 0.98f, 0.80f, 0.22f, 60f, 0.85f)

        // 3D Golden Kodanda Bow + String
        drawPart(
            meshes.bowCurve,
            rootMatrix,
            -0.55f, -0.12f, 0.22f,
            1f, 1f, 1f,
            0.99f, 0.80f, 0.24f,
            shininess = 68f, spec = 0.92f,
            rotZ = 8f,
        )
        drawPart(
            meshes.bowString,
            rootMatrix,
            -0.58f, -0.12f, 0.22f,
            1f, 1f, 1f,
            0.98f, 0.96f, 0.88f,
            shininess = 40f, spec = 0.50f,
            rotZ = 8f,
        )

        // Right arm (raised joyfully in Blessing / wave!)
        val waveAngle = when (curMood) {
            LordRamRenderer.Mood.BLESSING -> -26f + sin(t * 5.2f) * 14f
            LordRamRenderer.Mood.LAUGHING -> -32f + sin(t * 10f) * 18f
            LordRamRenderer.Mood.SPEAKING -> -18f + sin(t * 3.8f) * (5f + 12f * smoothEnergy)
            else -> -12f + sin(t * 1.9f) * 4f
        }
        Matrix.setIdentityM(tempMatrix, 0)
        Matrix.multiplyMM(tempMatrix, 0, rootMatrix, 0, identityAt(0.32f, -0.14f, 0.08f), 0)
        Matrix.rotateM(tempMatrix, 0, waveAngle, 0f, 0f, 1f)
        drawPart(meshes.arm, tempMatrix, 0.09f, -0.06f, 0.06f, 1f, 1f, 1f, 0.45f, 0.75f, 0.96f, 24f, 0.30f, rotZ = -138f)
        // Raised palm (Abhaya Mudra)
        drawPart(meshes.sphere, tempMatrix, 0.21f, 0.14f, 0.20f, 0.082f, 0.105f, 0.048f, 0.50f, 0.80f, 0.98f, 24f, 0.32f)
        // Rosy blessing palm center dot
        drawPart(meshes.sphere, tempMatrix, 0.21f, 0.14f, 0.24f, 0.032f, 0.032f, 0.018f, 0.98f, 0.55f, 0.58f, 18f, 0.20f)
        // Golden wrist bangle
        drawPart(meshes.sphere, tempMatrix, 0.18f, 0.04f, 0.16f, 0.085f, 0.03f, 0.085f, 0.98f, 0.80f, 0.22f, 60f, 0.85f)
    }

    private fun drawHeadAndCrown(t: Float, curMood: LordRamRenderer.Mood) {
        val nodDeg = when (curMood) {
            LordRamRenderer.Mood.SPEAKING -> sin(t * 7.5f) * (2.5f + 7f * smoothEnergy)
            LordRamRenderer.Mood.LAUGHING -> -8f + sin(t * 14f) * 6f
            LordRamRenderer.Mood.LISTENING -> 5f + sin(t * 2.2f) * 2.5f
            else -> sin(t * 1.5f) * 2.2f
        }
        val headTiltZ = when (curMood) {
            LordRamRenderer.Mood.LISTENING -> 8f
            LordRamRenderer.Mood.LAUGHING -> sin(t * 9f) * 7f
            else -> sin(t * 1.1f) * 2.5f
        }

        Matrix.setIdentityM(headMatrix, 0)
        Matrix.multiplyMM(headMatrix, 0, rootMatrix, 0, identityAt(0f, 0.30f, 0.03f), 0)
        Matrix.rotateM(headMatrix, 0, nodDeg, 1f, 0f, 0f)
        Matrix.rotateM(headMatrix, 0, headTiltZ, 0f, 0f, 1f)

        // Smooth cute celestial blue head
        drawPart(
            meshes.head,
            headMatrix,
            0f, 0f, 0f,
            1f, 1f, 1f,
            0.50f, 0.80f, 0.98f,
            shininess = 28f, spec = 0.36f,
        )

        // Cute sculpted ears + golden kundal earrings
        for (side in floatArrayOf(-1f, 1f)) {
            drawPart(meshes.sphere, headMatrix, side * 0.43f, -0.02f, -0.02f, 0.085f, 0.11f, 0.06f, 0.48f, 0.78f, 0.97f, 22f, 0.3f)
            drawPart(meshes.sphere, headMatrix, side * 0.45f, -0.14f, 0.01f, 0.055f, 0.055f, 0.055f, 0.99f, 0.80f, 0.22f, 64f, 0.9f)
        }

        // Curly dark-indigo hair locks (Alakavali) around temples & back
        drawPart(meshes.sphere, headMatrix, 0f, 0.14f, -0.16f, 0.42f, 0.34f, 0.32f, 0.11f, 0.12f, 0.22f, 18f, 0.25f)
        for (side in floatArrayOf(-1f, 1f)) {
            drawPart(meshes.sphere, headMatrix, side * 0.36f, 0.12f, 0.14f, 0.12f, 0.13f, 0.12f, 0.11f, 0.12f, 0.22f, 18f, 0.25f)
            drawPart(meshes.sphere, headMatrix, side * 0.39f, -0.02f, 0.09f, 0.10f, 0.11f, 0.10f, 0.11f, 0.12f, 0.22f, 18f, 0.25f)
        }

        // Forehead Golden Urdhva Pundra Tilak + Red Kumkum Bindu
        drawPart(meshes.tilakU, headMatrix, 0f, 0.18f, 0.378f, 1f, 1f, 1f, 1.0f, 0.88f, 0.34f, 64f, 0.85f)
        drawPart(meshes.sphere, headMatrix, 0f, 0.165f, 0.395f, 0.024f, 0.036f, 0.02f, 0.90f, 0.12f, 0.14f, 40f, 0.6f)

        // Rosy glowing cheeks
        for (side in floatArrayOf(-1f, 1f)) {
            drawPart(meshes.sphere, headMatrix, side * 0.25f, -0.07f, 0.345f, 0.095f, 0.068f, 0.045f, 0.98f, 0.56f, 0.62f, 14f, 0.18f)
        }

        // Cute button nose
        drawPart(meshes.sphere, headMatrix, 0f, -0.015f, 0.425f, 0.045f, 0.042f, 0.045f, 0.56f, 0.85f, 0.99f, 30f, 0.45f)

        // Natural blink cycle every 3.4s
        val blinkCycle = t % 3.4f
        val blinkFactor = if (blinkCycle > 3.24f) 1f - abs(blinkCycle - 3.32f) / 0.08f else 0f
        val isLaughEyes = curMood == LordRamRenderer.Mood.LAUGHING

        // Glossy 3D Eyes + Eyelids + Brows
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * 0.155f
            val ey = 0.065f
            val ez = 0.355f
            // Eyeball sclera
            drawPart(meshes.sphere, headMatrix, ex, ey, ez, 0.082f, 0.090f, 0.045f, 0.99f, 0.99f, 0.99f, 60f, 0.85f)
            // Deep warm dark iris
            drawPart(meshes.sphere, headMatrix, ex, ey - 0.005f, ez + 0.030f, 0.055f, 0.064f, 0.028f, 0.11f, 0.08f, 0.16f, 90f, 1.0f)
            // Shiny eye catchlights
            drawPart(meshes.sphere, headMatrix, ex + 0.018f, ey + 0.020f, ez + 0.054f, 0.018f, 0.018f, 0.012f, 1.0f, 1.0f, 1.0f, 100f, 1.0f)

            // Upper eyelid (animates smoothly on blink or joyful squint)
            val lidScaleY = (0.28f + blinkFactor * 0.72f + if (isLaughEyes) 0.55f else 0f).coerceAtMost(1.05f)
            drawPart(
                meshes.sphere,
                headMatrix,
                ex, ey + 0.058f - lidScaleY * 0.048f, ez + 0.018f,
                0.088f, 0.085f * lidScaleY, 0.055f,
                0.47f, 0.77f, 0.96f,
                22f, 0.25f,
            )

            // Expressive arched brow
            val browLift = if (curMood == LordRamRenderer.Mood.LISTENING) 0.02f else smoothEnergy * 0.018f
            drawPart(
                meshes.sphere,
                headMatrix,
                ex, ey + 0.118f + browLift, ez + 0.022f,
                0.072f, 0.018f, 0.022f,
                0.10f, 0.10f, 0.20f,
                20f, 0.2f,
                rotZ = side * -12f,
            )
        }

        // Voice-reactive 3D Mouth & Joyful Smile
        val mouthOpen = when (curMood) {
            LordRamRenderer.Mood.LAUGHING -> 0.55f + 0.35f * abs(sin(t * 13f))
            LordRamRenderer.Mood.SPEAKING -> (0.12f + smoothEnergy * 0.88f).coerceIn(0.08f, 1f)
            else -> 0.05f
        }
        if (mouthOpen > 0.10f) {
            // Open cheerful 3D mouth cavity
            val openRy = 0.025f + mouthOpen * 0.068f
            val openRx = 0.085f + mouthOpen * 0.032f
            drawPart(meshes.sphere, headMatrix, 0f, -0.155f, 0.365f, openRx, openRy, 0.045f, 0.52f, 0.10f, 0.16f, 20f, 0.25f)
            // Bright upper teeth / joyful lip curve
            drawPart(meshes.sphere, headMatrix, 0f, -0.155f + openRy * 0.55f, 0.388f, openRx * 0.78f, 0.018f, 0.022f, 1.0f, 0.98f, 0.94f, 40f, 0.4f)
            // Rosy tongue inside
            drawPart(meshes.sphere, headMatrix, 0f, -0.155f - openRy * 0.45f, 0.382f, openRx * 0.55f, openRy * 0.35f, 0.025f, 0.94f, 0.44f, 0.52f, 18f, 0.2f)
        } else {
            // Sweet resting smile crescent
            drawPart(meshes.smileArc, headMatrix, 0f, -0.15f, 0.388f, 1f, 1f, 1f, 0.62f, 0.18f, 0.22f, 30f, 0.35f)
        }

        // Tiered 3D Golden Mukut (Crown) + Ruby Center Gem + Peacock Plume
        drawPart(meshes.crown, headMatrix, 0f, 0.34f, 0f, 1f, 1f, 1f, 0.99f, 0.80f, 0.22f, 72f, 0.95f)
        drawPart(meshes.sphere, headMatrix, 0f, 0.44f, 0.295f, 0.048f, 0.060f, 0.036f, 0.92f, 0.12f, 0.26f, 90f, 1.0f)
        drawPart(meshes.sphere, headMatrix, -0.16f, 0.41f, 0.245f, 0.032f, 0.038f, 0.028f, 0.12f, 0.76f, 0.48f, 80f, 0.9f)
        drawPart(meshes.sphere, headMatrix, 0.16f, 0.41f, 0.245f, 0.032f, 0.038f, 0.028f, 0.12f, 0.76f, 0.48f, 80f, 0.9f)
        // Curved Emerald-Gold Peacock Feather on crown
        drawPart(meshes.feather, headMatrix, 0.14f, 0.74f, -0.02f, 1f, 1f, 1f, 0.08f, 0.66f, 0.56f, 44f, 0.55f, rotZ = -18f)
        drawPart(meshes.sphere, headMatrix, 0.22f, 0.86f, 0.01f, 0.055f, 0.072f, 0.026f, 0.14f, 0.34f, 0.88f, 64f, 0.85f, rotZ = -18f)
        drawPart(meshes.sphere, headMatrix, 0.22f, 0.86f, 0.024f, 0.028f, 0.038f, 0.016f, 0.98f, 0.82f, 0.20f, 64f, 0.9f, rotZ = -18f)
    }

    private fun identityAt(x: Float, y: Float, z: Float): FloatArray {
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x, y, z)
        return m
    }

    private fun drawPart(
        mesh: RamMesh,
        parent: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        r: Float,
        g: Float,
        b: Float,
        shininess: Float,
        spec: Float,
        rotZ: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotZ != 0f) {
            Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, parent, 0, modelMatrix, 0)
        drawRaw(mesh, combined, r, g, b, shininess, spec)
    }

    private fun drawRaw(
        mesh: RamMesh,
        model: FloatArray,
        r: Float,
        g: Float,
        b: Float,
        shininess: Float,
        spec: Float,
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvpMatrixLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelMatrixLoc, 1, false, model, 0)
        GLES20.glUniform3f(uColorLoc, r, g, b)
        GLES20.glUniform2f(uSpecParamsLoc, shininess, spec)

        GLES20.glEnableVertexAttribArray(aPositionLoc)
        GLES20.glVertexAttribPointer(aPositionLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.vertices)

        GLES20.glEnableVertexAttribArray(aNormalLoc)
        GLES20.glVertexAttribPointer(aNormalLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normals)

        GLES20.glDrawElements(
            GLES20.GL_TRIANGLES,
            mesh.indexCount,
            GLES20.GL_UNSIGNED_SHORT,
            mesh.indices,
        )

        GLES20.glDisableVertexAttribArray(aPositionLoc)
        GLES20.glDisableVertexAttribArray(aNormalLoc)
    }

    // ---- Procedural 3D Mesh Library ----

    private class RamMesh(
        val vertices: FloatBuffer,
        val normals: FloatBuffer,
        val indices: ShortBuffer,
        val indexCount: Int,
    )

    private class RamMeshSet(
        val sphere: RamMesh,
        val head: RamMesh,
        val torso: RamMesh,
        val dhotiBase: RamMesh,
        val plinth: RamMesh,
        val innerCushion: RamMesh,
        val petal: RamMesh,
        val haloRing: RamMesh,
        val haloGem: RamMesh,
        val beltRing: RamMesh,
        val garlandRing: RamMesh,
        val sash: RamMesh,
        val arm: RamMesh,
        val bowCurve: RamMesh,
        val bowString: RamMesh,
        val crown: RamMesh,
        val feather: RamMesh,
        val tilakU: RamMesh,
        val smileArc: RamMesh,
        val sparkle: RamMesh,
    )

    private fun buildRamMeshSet(): RamMeshSet {
        return RamMeshSet(
            sphere = buildEllipsoid(1f, 1f, 1f, 22, 16),
            head = buildChibiHeadMesh(),
            torso = buildLathe(
                profile = listOf(
                    0.34f to -0.22f,
                    0.30f to -0.05f,
                    0.31f to 0.14f,
                    0.26f to 0.28f,
                    0.13f to 0.34f,
                    0.11f to 0.42f,
                ),
                slices = 28,
            ),
            dhotiBase = buildLathe(
                profile = listOf(
                    0.46f to -0.16f,
                    0.48f to -0.04f,
                    0.40f to 0.10f,
                    0.34f to 0.18f,
                ),
                slices = 28,
            ),
            plinth = buildLathe(
                profile = listOf(
                    0.76f to -0.14f,
                    0.78f to -0.06f,
                    0.68f to 0.02f,
                    0.64f to 0.10f,
                    0.01f to 0.12f,
                ),
                slices = 32,
            ),
            innerCushion = buildEllipsoid(0.50f, 0.13f, 0.50f, 24, 14),
            petal = buildLotusPetalMesh(),
            haloRing = buildTorus(majorR = 0.64f, minorR = 0.036f, majorSegs = 40, minorSegs = 12),
            haloGem = buildEllipsoid(0.032f, 0.075f, 0.022f, 12, 10),
            beltRing = buildTorus(majorR = 0.325f, minorR = 0.030f, majorSegs = 32, minorSegs = 10, tiltX = 90f),
            garlandRing = buildTorus(majorR = 0.265f, minorR = 0.034f, majorSegs = 32, minorSegs = 10, tiltX = 68f),
            sash = buildTube(
                points = listOf(
                    floatArrayOf(-0.24f, 0.28f, 0.14f),
                    floatArrayOf(-0.08f, 0.10f, 0.28f),
                    floatArrayOf(0.14f, -0.08f, 0.29f),
                    floatArrayOf(0.28f, -0.22f, 0.12f),
                ),
                radius = 0.072f,
                radialSegs = 12,
            ),
            arm = buildTube(
                points = listOf(
                    floatArrayOf(0f, 0.16f, 0f),
                    floatArrayOf(0.03f, 0.0f, 0.04f),
                    floatArrayOf(0.0f, -0.18f, 0.12f),
                ),
                radius = 0.075f,
                radialSegs = 14,
            ),
            bowCurve = buildTube(
                points = (0..18).map { idx ->
                    val u = (idx / 18f) * 2f - 1f // -1 .. +1
                    val ang = u * 1.15f
                    floatArrayOf(-0.18f * cos(ang), 0.72f * sin(ang), 0f)
                },
                radius = 0.026f,
                radialSegs = 10,
            ),
            bowString = buildTube(
                points = listOf(
                    floatArrayOf(-0.07f, -0.66f, 0f),
                    floatArrayOf(-0.07f, 0.66f, 0f),
                ),
                radius = 0.008f,
                radialSegs = 8,
            ),
            crown = buildLathe(
                profile = listOf(
                    0.34f to 0.00f,
                    0.36f to 0.08f,
                    0.30f to 0.12f,
                    0.31f to 0.22f,
                    0.23f to 0.31f,
                    0.24f to 0.38f,
                    0.15f to 0.48f,
                    0.07f to 0.57f,
                    0.01f to 0.62f,
                ),
                slices = 32,
            ),
            feather = buildEllipsoid(0.075f, 0.22f, 0.022f, 16, 12),
            tilakU = buildTube(
                points = listOf(
                    floatArrayOf(-0.038f, 0.068f, 0f),
                    floatArrayOf(-0.030f, -0.045f, 0.01f),
                    floatArrayOf(0f, -0.068f, 0.014f),
                    floatArrayOf(0.030f, -0.045f, 0.01f),
                    floatArrayOf(0.038f, 0.068f, 0f),
                ),
                radius = 0.014f,
                radialSegs = 8,
            ),
            smileArc = buildTube(
                points = listOf(
                    floatArrayOf(-0.095f, 0.026f, -0.018f),
                    floatArrayOf(-0.045f, -0.006f, 0f),
                    floatArrayOf(0f, -0.016f, 0.006f),
                    floatArrayOf(0.045f, -0.006f, 0f),
                    floatArrayOf(0.095f, 0.026f, -0.018f),
                ),
                radius = 0.014f,
                radialSegs = 8,
            ),
            sparkle = buildEllipsoid(0.038f, 0.038f, 0.038f, 10, 8),
        )
    }

    private fun buildChibiHeadMesh(): RamMesh {
        // Soft chibi head: wide warm cheeks slightly below mid-height, rounded cranium
        val stacks = 28
        val slices = 36
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val inds = ArrayList<Short>()

        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = (v - 0.5f) * PI.toFloat()
            val sinPhi = sin(phi)
            val cosPhi = cos(phi)
            // Wider gentle cheeks near phi ≈ -0.18
            val cheekBoost = 1f + 0.06f * cos((phi + 0.18f) * 2.5f)
            val rx = 0.435f * cheekBoost
            val ry = 0.415f
            val rz = 0.410f

            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * 2f * PI.toFloat()
                val x = rx * cosPhi * cos(theta)
                val y = ry * sinPhi
                val z = rz * cosPhi * sin(theta)
                verts.add(x); verts.add(y); verts.add(z)
                val nx = x / (rx * rx)
                val ny = y / (ry * ry)
                val nz = z / (rz * rz)
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                norms.add(nx / len); norms.add(ny / len); norms.add(nz / len)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return toRamMesh(verts, norms, inds)
    }

    private fun buildEllipsoid(
        rx: Float,
        ry: Float,
        rz: Float,
        slices: Int,
        stacks: Int,
    ): RamMesh {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..stacks) {
            val phi = (i.toFloat() / stacks - 0.5f) * PI.toFloat()
            val cPhi = cos(phi)
            val sPhi = sin(phi)
            for (j in 0..slices) {
                val theta = (j.toFloat() / slices) * 2f * PI.toFloat()
                val cTh = cos(theta)
                val sTh = sin(theta)
                val x = rx * cPhi * cTh
                val y = ry * sPhi
                val z = rz * cPhi * sTh
                verts.add(x); verts.add(y); verts.add(z)
                val nx = cPhi * cTh / rx
                val ny = sPhi / ry
                val nz = cPhi * sTh / rz
                val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                norms.add(nx / l); norms.add(ny / l); norms.add(nz / l)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return toRamMesh(verts, norms, inds)
    }

    private fun buildLotusPetalMesh(): RamMesh {
        // Tapered cupped lotus petal oriented upward along +Y
        val rows = 10
        val cols = 10
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..rows) {
            val v = i.toFloat() / rows // 0 bottom -> 1 tip
            val width = sin(v * PI.toFloat()) * 0.16f
            val y = v * 0.34f
            val cupZ = -sin(v * PI.toFloat()) * 0.06f
            for (j in 0..cols) {
                val u = (j.toFloat() / cols) * 2f - 1f
                val x = u * width
                val z = cupZ + (u * u) * 0.035f + if (j == 0 || j == cols) -0.01f else 0f
                verts.add(x); verts.add(y); verts.add(z)
                val nx = x * 0.8f
                val ny = 0.25f
                val nz = 1.0f
                val l = sqrt(nx * nx + ny * ny + nz * nz)
                norms.add(nx / l); norms.add(ny / l); norms.add(nz / l)
            }
        }
        val stride = cols + 1
        for (i in 0 until rows) {
            for (j in 0 until cols) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return toRamMesh(verts, norms, inds)
    }

    private fun buildLathe(
        profile: List<Pair<Float, Float>>,
        slices: Int,
    ): RamMesh {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in profile.indices) {
            val (r, y) = profile[i]
            val prev = profile[(i - 1).coerceAtLeast(0)]
            val next = profile[(i + 1).coerceAtMost(profile.lastIndex)]
            val dr = next.first - prev.first
            val dy = next.second - prev.second
            for (j in 0..slices) {
                val theta = (j.toFloat() / slices) * 2f * PI.toFloat()
                val c = cos(theta)
                val s = sin(theta)
                verts.add(r * c); verts.add(y); verts.add(r * s)
                val nx = dy * c
                val ny = -dr
                val nz = dy * s
                val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                norms.add(nx / l); norms.add(ny / l); norms.add(nz / l)
            }
        }
        val stride = slices + 1
        for (i in 0 until profile.lastIndex) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return toRamMesh(verts, norms, inds)
    }

    private fun buildTorus(
        majorR: Float,
        minorR: Float,
        majorSegs: Int,
        minorSegs: Int,
        tiltX: Float = 0f,
    ): RamMesh {
        val tiltRad = tiltX * PI.toFloat() / 180f
        val ct = cos(tiltRad)
        val st = sin(tiltRad)
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in 0..majorSegs) {
            val u = (i.toFloat() / majorSegs) * 2f * PI.toFloat()
            val cu = cos(u)
            val su = sin(u)
            for (j in 0..minorSegs) {
                val v = (j.toFloat() / minorSegs) * 2f * PI.toFloat()
                val cv = cos(v)
                val sv = sin(v)
                val px = (majorR + minorR * cv) * cu
                val py = (majorR + minorR * cv) * su
                val pz = minorR * sv
                verts.add(px)
                verts.add(py * ct - pz * st)
                verts.add(py * st + pz * ct)

                val nx = cv * cu
                val ny = cv * su
                val nz = sv
                norms.add(nx)
                norms.add(ny * ct - nz * st)
                norms.add(ny * st + nz * ct)
            }
        }
        val stride = minorSegs + 1
        for (i in 0 until majorSegs) {
            for (j in 0 until minorSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return toRamMesh(verts, norms, inds)
    }

    private fun buildTube(
        points: List<FloatArray>,
        radius: Float,
        radialSegs: Int,
    ): RamMesh {
        val verts = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (i in points.indices) {
            val p = points[i]
            val prev = points[(i - 1).coerceAtLeast(0)]
            val next = points[(i + 1).coerceAtMost(points.lastIndex)]
            var tx = next[0] - prev[0]
            var ty = next[1] - prev[1]
            var tz = next[2] - prev[2]
            val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
            tx /= tLen; ty /= tLen; tz /= tLen

            // Arbitrary orthogonal basis (up or right)
            val ux = if (abs(tx) < 0.8f) 1f else 0f
            val uy = if (abs(tx) < 0.8f) 0f else 1f
            val uz = 0f

            var bx = ty * uz - tz * uy
            var by = tz * ux - tx * uz
            var bz = tx * uy - ty * ux
            val bLen = sqrt(bx * bx + by * by + bz * bz).coerceAtLeast(1e-5f)
            bx /= bLen; by /= bLen; bz /= bLen

            val nx = ty * bz - tz * by
            val ny = tz * bx - tx * bz
            val nz = tx * by - ty * bx

            for (j in 0..radialSegs) {
                val theta = (j.toFloat() / radialSegs) * 2f * PI.toFloat()
                val c = cos(theta)
                val s = sin(theta)
                val rx = nx * c + bx * s
                val ry = ny * c + by * s
                val rz = nz * c + bz * s
                verts.add(p[0] + rx * radius)
                verts.add(p[1] + ry * radius)
                verts.add(p[2] + rz * radius)
                norms.add(rx); norms.add(ry); norms.add(rz)
            }
        }
        val stride = radialSegs + 1
        for (i in 0 until points.lastIndex) {
            for (j in 0 until radialSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return toRamMesh(verts, norms, inds)
    }

    private fun toRamMesh(
        verts: List<Float>,
        norms: List<Float>,
        inds: List<Short>,
    ): RamMesh {
        val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        verts.forEach { vb.put(it) }
        vb.position(0)

        val nb = ByteBuffer.allocateDirect(norms.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        norms.forEach { nb.put(it) }
        nb.position(0)

        val ib = ByteBuffer.allocateDirect(inds.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        inds.forEach { ib.put(it) }
        ib.position(0)

        return RamMesh(vb, nb, ib, inds.size)
    }

    private fun createProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            void main() {
                vec4 worldPos = uModelMatrix * aPosition;
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMvpMatrix * aPosition;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uViewPos;
            uniform vec2 uSpecParams;
            uniform vec3 uRimColor;
            varying vec3 vWorldNormal;
            varying vec3 vWorldPos;
            void main() {
                vec3 N = normalize(vWorldNormal);
                if (!gl_FrontFacing) N = -N;
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uViewPos - vWorldPos);
                vec3 H = normalize(L + V);

                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = uColor * mix(vec3(0.42, 0.30, 0.25), vec3(0.56, 0.52, 0.48), hemi);

                float diff = max(dot(N, L), 0.0);
                vec3 diffuse = uColor * (diff * 0.72);

                float specPow = max(uSpecParams.x, 4.0);
                float spec = pow(max(dot(N, H), 0.0), specPow) * uSpecParams.y;
                vec3 specular = vec3(1.0, 0.97, 0.88) * spec;

                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.4) * 0.36;
                vec3 finalColor = clamp(ambient + diffuse + specular + uRimColor * rim, 0.0, 1.0);
                gl_FragColor = vec4(finalColor, 1.0);
            }
        """
    }
}

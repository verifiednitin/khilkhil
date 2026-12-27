package com.nitinindore99.balram

import com.nitinindore99.balram.renderer.BabyRamStageController
import com.nitinindore99.balram.renderer.BodyZone
import com.nitinindore99.balram.renderer.LordRamRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class ProceduralPoseUnitTest {

    @Test
    fun staticMeshIdleBreathesAndListeningLeansForward() {
        val controller = BabyRamStageController()
        controller.updateAvailableClips(emptySet())

        val frame1 = controller.step(0.35f, rawVoiceEnergy = 0f, clipDurations = emptyMap())
        val frame2 = controller.step(0.35f, rawVoiceEnergy = 0f, clipDurations = emptyMap())

        assertTrue(frame1.proceduralPose.offsetY >= 0f)
        assertNotEquals(frame1.proceduralPose, frame2.proceduralPose)
        assertTrue(frame2.proceduralPose.scaleY in 0.95f..1.05f)

        controller.setMood(LordRamRenderer.Mood.LISTENING)
        val listenFrame = controller.step(0.10f, rawVoiceEnergy = 0f, clipDurations = emptyMap())
        assertTrue(listenFrame.proceduralPose.rotXDeg < 0f)
    }

    @Test
    fun staticMeshSpeaksInSyncWithVoiceEnergy() {
        val controller = BabyRamStageController()
        controller.updateAvailableClips(emptySet())
        controller.setMood(LordRamRenderer.Mood.SPEAKING)

        val quiet = controller.step(0.12f, rawVoiceEnergy = 0.0f, clipDurations = emptyMap())
        var loud = quiet
        repeat(6) {
            loud = controller.step(0.08f, rawVoiceEnergy = 0.95f, clipDurations = emptyMap())
        }

        assertTrue(loud.proceduralPose.offsetY > quiet.proceduralPose.offsetY)
        assertTrue(abs(loud.proceduralPose.scaleY - 1f) > 0.01f)
    }

    @Test
    fun staticMeshTouchZonesAndDanceDriveDistinctProceduralPoses() {
        val controller = BabyRamStageController()
        controller.updateAvailableClips(emptySet())

        // Probe vertical slices at center X to find a center zone (BELLY/CHEEKS/HEAD/CROWN) and FEET
        val samples = listOf(0.14f, 0.28f, 0.42f, 0.56f, 0.72f, 0.88f)
        val triggeredZones = mutableSetOf<BodyZone>()
        for (ny in samples) {
            val event = controller.triggerBodyTap(normX = 0.50f, normY = ny, aspect = 0.65f)
            triggeredZones += event.zone
            val pose = controller.step(0.30f, rawVoiceEnergy = 0f, clipDurations = emptyMap()).proceduralPose
            assertTrue(
                "Zone ${event.zone} should produce visible motion",
                pose.offsetY > 0f || abs(pose.rotXDeg) > 0.1f || abs(pose.rotYDeg) > 0.1f || abs(pose.rotZDeg) > 0.1f,
            )
            // Let the active one-shot reaction finish completely before next zone test
            repeatStep(controller, steps = 50, dt = 0.045f, durations = emptyMap())
        }
        assertTrue("Expected multiple distinct zones along center vertical axis", triggeredZones.size >= 3)

        val handsEvent = controller.triggerBodyTap(normX = 0.20f, normY = 0.55f, aspect = 0.65f)
        val handsPose = controller.step(0.25f, rawVoiceEnergy = 0f, clipDurations = emptyMap()).proceduralPose
        assertTrue(
            "Hands tap (${handsEvent.zone}) should gently bounce/sway while facing front",
            (handsPose.offsetY > 0f || abs(handsPose.rotZDeg) > 0.5f) && abs(handsPose.rotYDeg) < 25f,
        )

        controller.setDancing(true)
        val dance1 = controller.step(0.25f, rawVoiceEnergy = 0f, clipDurations = emptyMap()).proceduralPose
        val dance2 = controller.step(0.25f, rawVoiceEnergy = 0f, clipDurations = emptyMap()).proceduralPose
        assertNotEquals(dance1, dance2)
        assertTrue(dance1.offsetY > 0f || abs(dance1.rotYDeg) > 0.5f)
    }

    @Test
    fun mobileGlbExistsUnder25Mb() {
        val mobileGlb = resolveMobileGlbFile()
        assertTrue("ramji_mobile.glb should exist in assets/character", mobileGlb != null)
        val sizeBytes = mobileGlb!!.length()
        assertEquals("ramji_mobile.glb", mobileGlb.name)
        assertTrue(
            "ramji_mobile.glb ($sizeBytes bytes) must be non-empty and under 25 MB",
            sizeBytes in 100_000L..(25L * 1024L * 1024L),
        )
    }

    @Test
    fun mobileGlbContains19Bones8MorphsAnd20Animations() {
        val mobileGlb = resolveMobileGlbFile()!!
        val bytes = mobileGlb.readBytes()
        assertTrue("GLB file should be at least 20 bytes", bytes.size > 20)
        val bb = ByteBuffer.wrap(bytes, 0, 20).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("Magic must be glTF", 0x46546C67, bb.int)
        assertEquals("Version must be glTF 2", 2, bb.int)
        bb.int // total length
        val jsonLen = bb.int
        assertEquals("First chunk must be JSON", 0x4E4F534A, bb.int)
        val gltfJson = String(bytes, 20, jsonLen, Charsets.UTF_8)

        assertTrue("Missing skin armature", gltfJson.contains("\"skins\"") && gltfJson.contains("RamjiArmature"))

        val expectedBones = listOf(
            "Hips", "Spine", "Chest", "Neck", "Head",
            "Shoulder_L", "UpperArm_L", "Forearm_L", "Hand_L",
            "Shoulder_R", "UpperArm_R", "Forearm_R", "Hand_R",
            "Thigh_L", "Shin_L", "Foot_L",
            "Thigh_R", "Shin_R", "Foot_R",
        )
        for (bone in expectedBones) {
            assertTrue("Missing bone '$bone' in GLB JSON", gltfJson.contains("\"name\":\"$bone\""))
        }

        val expectedMorphs = listOf(
            "eyeBlinkLeft", "eyeBlinkRight", "jawOpen",
            "mouthSmileLeft", "mouthSmileRight",
            "viseme_aa", "viseme_o", "viseme_ee",
        )
        for (morph in expectedMorphs) {
            assertTrue("Missing morph target '$morph' in GLB JSON", gltfJson.contains("\"$morph\""))
        }

        val expectedClips = listOf(
            "Idle", "LookAround", "Blink", "Wave", "Namaste", "Blessing",
            "Clap", "Nod", "ShakeHead", "Laugh", "Shy", "TummyTickle",
            "HeadTouch", "FootTouch", "Jump", "Sit", "Talk",
            "Dance", "DanceFolk", "DanceBhajan",
        )
        for (clip in expectedClips) {
            assertTrue("Missing animation '$clip' in GLB JSON", gltfJson.contains("\"name\":\"$clip\""))
        }
        assertTrue("Circular Spin clip must be removed", !gltfJson.contains("\"name\":\"Spin\""))
        assertTrue("Expected sparse morph targets for high-poly optimization", gltfJson.contains("\"sparse\""))
    }

    @Test
    fun stageGlbContainsDetailedPbrTexturesAndMaterials() {
        val stageGlb = listOf(
            File("src/main/assets/Environment/ayodhya_stage.glb"),
            File("app/src/main/assets/Environment/ayodhya_stage.glb"),
        ).firstOrNull { it.exists() }
        assertTrue("ayodhya_stage.glb should exist in assets/Environment", stageGlb != null)
        val sizeBytes = stageGlb!!.length()
        assertTrue("Stage GLB ($sizeBytes bytes) should contain rich PBR textures (>500 KB, <8 MB)", sizeBytes in 500_000L..(8L * 1024L * 1024L))
        val raw = stageGlb.readBytes()
        val jsonLen = ByteBuffer.wrap(raw, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val stageJson = String(raw, 20, jsonLen, Charsets.UTF_8)
        for (mat in listOf("MarbleLotusDais", "CarvedSandstone", "TempleGoldBrass", "MarigoldJasmineGarland", "DiyaFlameGlow", "AyodhyaSkyBackdrop")) {
            assertTrue("Missing PBR stage material $mat", stageJson.contains(mat))
        }
        assertTrue("Stage GLB must embed PBR images", stageJson.contains("\"images\""))
    }

    @Test
    fun touchZonesRotateAndBlendSmoothlyBackToIdle() {
        val allClips = setOf(
            BabyRamStageController.CLIP_IDLE,
            BabyRamStageController.CLIP_LOOK_AROUND,
            BabyRamStageController.CLIP_BLINK,
            BabyRamStageController.CLIP_WAVE,
            BabyRamStageController.CLIP_NAMASTE,
            BabyRamStageController.CLIP_BLESSING,
            BabyRamStageController.CLIP_CLAP,
            BabyRamStageController.CLIP_NOD,
            BabyRamStageController.CLIP_SHAKE_HEAD,
            BabyRamStageController.CLIP_LAUGH,
            BabyRamStageController.CLIP_SHY,
            BabyRamStageController.CLIP_TUMMY_TICKLE,
            BabyRamStageController.CLIP_HEAD_TOUCH,
            BabyRamStageController.CLIP_FOOT_TOUCH,
            BabyRamStageController.CLIP_JUMP,
            BabyRamStageController.CLIP_SIT,
            BabyRamStageController.CLIP_TALK,
            BabyRamStageController.CLIP_DANCE,
            BabyRamStageController.CLIP_DANCE_FOLK,
            BabyRamStageController.CLIP_DANCE_BHAJAN,
        )
        val controller = BabyRamStageController()
        controller.updateAvailableClips(allClips)

        // All 6 zones must rotate through >= 3 variations and resolve to real clips
        for (zone in BodyZone.entries) {
            val clips = (0 until 4).map { idx ->
                val spec = com.nitinindore99.balram.renderer.CharacterHitZones.pickRotatingReaction(zone, idx)
                com.nitinindore99.balram.renderer.CharacterHitZones.resolveBestClip(spec.preferredClips, allClips)
            }
            assertTrue("Zone $zone should resolve distinct clip variations", clips.toSet().size >= 3)
            assertTrue("All clips for $zone should exist in allClips", clips.all { it in allClips })
        }

        // Trigger body tap (Head -> Blessing) and verify smooth blend back to Idle after completion
        val tap = controller.triggerBodyTap(normX = 0.50f, normY = 0.41f, aspect = 0.45f)
        assertEquals(BodyZone.HEAD, tap.zone)
        val midFrame = controller.step(0.50f, rawVoiceEnergy = 0f, clipDurations = mapOf(BabyRamStageController.CLIP_BLESSING to 2.0f))
        assertEquals(BabyRamStageController.CLIP_BLESSING, midFrame.currentClip)

        // Advance past clip end -> crossfade starts smoothly back toward Idle
        val fadeStart = repeatStep(controller, steps = 44, dt = 0.045f, durations = mapOf(BabyRamStageController.CLIP_BLESSING to 2.0f))
        assertEquals(BabyRamStageController.CLIP_IDLE, fadeStart.currentClip)
        assertEquals(BabyRamStageController.CLIP_BLESSING, fadeStart.prevClip)
        assertTrue("Crossfade alpha should be smoothing in (0..1)", fadeStart.crossFadeAlpha in 0f..0.99f)

        val settled = repeatStep(controller, steps = 15, dt = 0.04f, durations = mapOf(BabyRamStageController.CLIP_BLESSING to 2.0f))
        assertEquals(BabyRamStageController.CLIP_IDLE, settled.currentClip)
        assertEquals(null, settled.prevClip)
        assertEquals(1f, settled.crossFadeAlpha, 0.001f)

        // Voice-triggered dances rotate cleanly across 3 forward-facing Bhajan dances (never Spin!)
        val seenDances = mutableSetOf<String>()
        repeat(3) {
            controller.setDancing(true)
            seenDances += controller.currentClip
            controller.setDancing(false)
        }
        assertEquals(
            setOf(
                BabyRamStageController.CLIP_DANCE,
                BabyRamStageController.CLIP_DANCE_FOLK,
                BabyRamStageController.CLIP_DANCE_BHAJAN,
            ),
            seenDances,
        )
    }

    private fun repeatStep(
        controller: BabyRamStageController,
        steps: Int,
        dt: Float,
        durations: Map<String, Float>,
    ): BabyRamStageController.FrameOutput {
        var last = controller.step(dt, 0f, durations)
        repeat(steps - 1) {
            last = controller.step(dt, 0f, durations)
        }
        return last
    }

    private fun resolveMobileGlbFile(): File? = listOf(
        File("src/main/assets/character/ramji_mobile.glb"),
        File("app/src/main/assets/character/ramji_mobile.glb"),
    ).firstOrNull { it.exists() }
}

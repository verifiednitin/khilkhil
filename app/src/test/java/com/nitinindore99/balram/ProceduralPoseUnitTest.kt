package com.nitinindore99.balram

import com.nitinindore99.balram.renderer.BabyRamStageController
import com.nitinindore99.balram.renderer.BodyZone
import com.nitinindore99.balram.renderer.LordRamRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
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
        val candidates = listOf(
            File("src/main/assets/character/ramji_mobile.glb"),
            File("app/src/main/assets/character/ramji_mobile.glb"),
        )
        val mobileGlb = candidates.firstOrNull { it.exists() }
        assertTrue("ramji_mobile.glb should exist in assets/character", mobileGlb != null)
        val sizeBytes = mobileGlb!!.length()
        assertEquals("ramji_mobile.glb", mobileGlb.name)
        assertTrue(
            "ramji_mobile.glb ($sizeBytes bytes) must be non-empty and under 25 MB",
            sizeBytes in 100_000L..(25L * 1024L * 1024L),
        )
    }
}

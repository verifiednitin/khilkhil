package com.nitinindore99.balram

import com.nitinindore99.balram.gemini.GeminiLiveProtocol
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.stories.HindiStories
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class BalRamUnitTests {

    @Test
    fun `gemini protocol uses gemini-live-1 on v1beta BidiGenerateContent`() {
        assertEquals("gemini-live-1", GeminiLiveProtocol.MODEL_NAME)
        val url = GeminiLiveProtocol.buildWebSocketUrl("test_key_123")
        assertTrue(url.startsWith("wss://"))
        assertTrue(url.contains("v1beta.GenerativeService.BidiGenerateContent"))
        assertTrue(url.contains("key=test_key_123"))
    }

    @Test
    fun `gemini setup payload sets minimal uppercase thinkingLevel audio modality and voice`() {
        val json = JSONObject(GeminiLiveProtocol.buildSetupJson(voiceName = "Fola"))
        val setup = json.getJSONObject("setup")
        assertEquals("models/gemini-live-1", setup.getString("model"))

        val genCfg = setup.getJSONObject("generationConfig")
        val modalities = genCfg.getJSONArray("responseModalities")
        assertEquals("AUDIO", modalities.getString(0))

        val voice = genCfg
            .getJSONObject("speechConfig")
            .getJSONObject("voiceConfig")
            .getJSONObject("prebuiltVoiceConfig")
            .getString("voiceName")
        assertEquals("Fola", voice)

        val thinkingLevel = genCfg
            .getJSONObject("thinkingConfig")
            .getString("thinkingLevel")
        assertEquals("MINIMAL", thinkingLevel)

        val sysText = setup
            .getJSONObject("systemInstruction")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertTrue(sysText.contains("Bal Ram"))
    }

    @Test
    fun `audio video and text payloads match BidiGenerateContent schema`() {
        val pcm = byteArrayOf(1, 2, 3, 4)
        val audioJson = JSONObject(GeminiLiveProtocol.buildAudioChunkJson(pcm))
        val audioBlob = audioJson.getJSONObject("realtimeInput").getJSONObject("audio")
        assertEquals("audio/pcm;rate=16000", audioBlob.getString("mimeType"))
        assertArrayEquals(pcm, Base64.getDecoder().decode(audioBlob.getString("data")))

        val jpeg = byteArrayOf(-1, -40, -1, -32)
        val videoJson = JSONObject(GeminiLiveProtocol.buildVideoFrameJson(jpeg))
        val videoBlob = videoJson.getJSONObject("realtimeInput").getJSONObject("video")
        assertEquals("image/jpeg", videoBlob.getString("mimeType"))
        assertArrayEquals(jpeg, Base64.getDecoder().decode(videoBlob.getString("data")))

        val textJson = JSONObject(GeminiLiveProtocol.buildTextTurnJson("Kahani sunao"))
        assertEquals("Kahani sunao", textJson.getJSONObject("realtimeInput").getString("text"))
    }

    @Test
    fun `parseServerMessage extracts setup audio transcripts interrupted and turnComplete`() {
        val setupEvents = GeminiLiveProtocol.parseServerMessage("""{"setupComplete":{}}""")
        assertTrue(setupEvents.any { it is GeminiLiveProtocol.ServerEvent.SetupComplete })

        val sampleAudio = Base64.getEncoder().encodeToString(byteArrayOf(10, 20, 30, 40))
        val serverMsg = """
            {
              "serverContent": {
                "interrupted": true,
                "turnComplete": true,
                "inputTranscription": { "text": "Namaste Ram ji" },
                "outputTranscription": { "text": "Jai Shri Ram!" },
                "modelTurn": {
                  "parts": [
                    {
                      "inlineData": {
                        "mimeType": "audio/pcm;rate=24000",
                        "data": "$sampleAudio"
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val events = GeminiLiveProtocol.parseServerMessage(serverMsg)
        assertTrue(events.any { it is GeminiLiveProtocol.ServerEvent.Interrupted })
        assertTrue(events.any { it is GeminiLiveProtocol.ServerEvent.TurnComplete })
        assertTrue(events.any {
            it is GeminiLiveProtocol.ServerEvent.InputTranscript && it.text == "Namaste Ram ji"
        })
        assertTrue(events.any {
            it is GeminiLiveProtocol.ServerEvent.OutputTranscript && it.text == "Jai Shri Ram!"
        })
        val audioEv = events.filterIsInstance<GeminiLiveProtocol.ServerEvent.AudioOutput>().firstOrNull()
        assertNotNull(audioEv)
        assertArrayEquals(byteArrayOf(10, 20, 30, 40), audioEv!!.pcm24k)

        assertTrue(GeminiLiveProtocol.parseServerMessage("not json").isEmpty())
    }

    @Test
    fun `hindi stories catalog has six complete child-friendly stories`() {
        val stories = HindiStories.all
        assertEquals(6, stories.size)
        val ids = stories.map { it.id }.toSet()
        assertEquals(stories.size, ids.size)

        for (story in stories) {
            assertTrue(story.titleHindi.isNotBlank())
            assertTrue(story.subtitleHindi.isNotBlank())
            assertTrue(story.moralHindi.isNotBlank())
            assertTrue("Expected at least 3 pages in ${story.id}", story.pages.size >= 3)
            for (page in story.pages) {
                assertTrue(page.hindiText.isNotBlank())
            }
        }

        assertNotNull(HindiStories.findById("chanda_mama"))
        assertNull(HindiStories.findById("missing_story"))
    }

    @Test
    fun `parent challenge accepts trimmed sum and rejects invalid answers`() {
        assertTrue(ParentSettingsStore.verifyParentChallenge(7, 5, "12"))
        assertTrue(ParentSettingsStore.verifyParentChallenge(7, 5, " 12 "))
        assertFalse(ParentSettingsStore.verifyParentChallenge(7, 5, "11"))
        assertFalse(ParentSettingsStore.verifyParentChallenge(7, 5, ""))
        assertFalse(ParentSettingsStore.verifyParentChallenge(7, 5, "twelve"))
    }

    @Test
    fun `lord ram hitTestZone is safe on zero bounds and maps distinct body regions`() {
        assertEquals(
            LordRamRenderer.TouchZone.FACE,
            LordRamRenderer.hitTestZone(100f, 100f, 0f, 0f),
        )

        val w = 1000f
        val h = 1000f
        assertEquals(
            LordRamRenderer.TouchZone.CROWN,
            LordRamRenderer.hitTestZone(w * 0.5f, h * 0.14f, w, h),
        )
        assertEquals(
            LordRamRenderer.TouchZone.FACE,
            LordRamRenderer.hitTestZone(w * 0.5f, h * 0.36f, w, h),
        )
        assertEquals(
            LordRamRenderer.TouchZone.HEART,
            LordRamRenderer.hitTestZone(w * 0.5f, h * 0.68f, w, h),
        )
        assertEquals(
            LordRamRenderer.TouchZone.BOW_HAND,
            LordRamRenderer.hitTestZone(w * 0.15f, h * 0.65f, w, h),
        )
    }
}

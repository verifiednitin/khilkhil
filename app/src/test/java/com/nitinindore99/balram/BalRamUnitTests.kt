package com.nitinindore99.balram

import com.nitinindore99.balram.audio.OfflineVoiceCommand
import com.nitinindore99.balram.audio.VoiceCommandRouter
import com.nitinindore99.balram.config.RamjiAppConfig
import com.nitinindore99.balram.gemini.ContentGuardrails
import com.nitinindore99.balram.gemini.GeminiLiveProtocol
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.gemini.RamjiQuestionEngine
import com.nitinindore99.balram.renderer.BabyRamStageController
import com.nitinindore99.balram.renderer.BodyZone
import com.nitinindore99.balram.renderer.CharacterHitZones
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.stories.HindiStories
import com.nitinindore99.balram.stories.StoryNarrator
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import kotlin.random.Random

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
    fun `gemini setup payload sets compression tools MINIMAL thinking and Ramji modern Hindi prompt`() {
        val json = JSONObject(GeminiLiveProtocol.buildSetupJson(voiceName = "Fola"))
        val setup = json.getJSONObject("setup")
        assertEquals("models/gemini-live-1", setup.getString("model"))
        assertTrue(setup.getJSONObject("contextWindowCompression").has("slidingWindow"))

        val tools = setup.getJSONArray("tools")
        assertTrue(tools.length() >= 1)
        val decls = tools.getJSONObject(0).getJSONArray("functionDeclarations")
        val toolNames = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }
        assertTrue(toolNames.contains("play_random_story"))
        assertTrue(toolNames.contains("open_stories_library"))
        assertTrue(toolNames.contains("set_camera_mode"))
        assertTrue(toolNames.contains("ask_random_question"))
        assertTrue(toolNames.contains("open_parent_settings"))
        assertTrue(toolNames.contains("open_about"))
        assertTrue(toolNames.contains("close_active_modal"))

        val genCfg = setup.getJSONObject("generationConfig")
        assertEquals("AUDIO", genCfg.getJSONArray("responseModalities").getString(0))
        assertEquals("MINIMAL", genCfg.getJSONObject("thinkingConfig").getString("thinkingLevel"))

        val sysText = setup
            .getJSONObject("systemInstruction")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertTrue(sysText.contains("Ramji"))
        assertTrue(sysText.contains("आज के समय की हिंदी"))
    }

    @Test
    fun `toolCall parsing and toolResponse serialization follow BidiGenerateContent contract`() {
        val msg = """
            {
              "toolCall": {
                "functionCalls": [
                  {
                    "id": "call_99",
                    "name": "set_camera_mode",
                    "args": { "enabled": true }
                  }
                ]
              }
            }
        """.trimIndent()
        val events = GeminiLiveProtocol.parseServerMessage(msg)
        val toolEv = events.filterIsInstance<GeminiLiveProtocol.ServerEvent.ToolCalls>().firstOrNull()
        assertNotNull(toolEv)
        assertEquals(1, toolEv!!.calls.size)
        assertEquals("call_99", toolEv.calls[0].id)
        assertEquals("set_camera_mode", toolEv.calls[0].name)
        assertEquals("true", toolEv.calls[0].args["enabled"])

        val respJson = JSONObject(
            GeminiLiveProtocol.buildToolResponseJson("call_99", "set_camera_mode", "ok"),
        )
        val fr = respJson
            .getJSONObject("toolResponse")
            .getJSONArray("functionResponses")
            .getJSONObject(0)
        assertEquals("call_99", fr.getString("id"))
        assertEquals("set_camera_mode", fr.getString("name"))
        assertEquals("ok", fr.getJSONObject("response").getString("result"))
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

        val textJson = JSONObject(GeminiLiveProtocol.buildTextTurnJson("कहानी सुनाओ"))
        assertEquals("कहानी सुनाओ", textJson.getJSONObject("realtimeInput").getString("text"))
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
                "inputTranscription": { "text": "नमस्ते रामजी" },
                "outputTranscription": { "text": "अरे बेटा, जय श्री राम!" },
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
            it is GeminiLiveProtocol.ServerEvent.InputTranscript && it.text == "नमस्ते रामजी"
        })
        assertTrue(events.any {
            it is GeminiLiveProtocol.ServerEvent.OutputTranscript && it.text == "अरे बेटा, जय श्री राम!"
        })
        val audioEv = events.filterIsInstance<GeminiLiveProtocol.ServerEvent.AudioOutput>().firstOrNull()
        assertNotNull(audioEv)
        assertArrayEquals(byteArrayOf(10, 20, 30, 40), audioEv!!.pcm24k)
        assertTrue(GeminiLiveProtocol.parseServerMessage("not json").isEmpty())
    }

    @Test
    fun `question engine contains all eleven everyday Hindi kid questions`() {
        val allQ = RamjiQuestionEngine.questions
        assertEquals(11, allQ.size)
        val joined = allQ.joinToString(" | ") { it.hindiText }
        assertTrue(joined.contains("नाम क्या है"))
        assertTrue(joined.contains("खाना खाया"))
        assertTrue(joined.contains("Mom"))
        assertTrue(joined.contains("पढ़ाई"))
        assertTrue(joined.contains("खिलौना"))
        assertTrue(joined.contains("बर्थडे"))
        assertTrue(joined.contains("मोजे"))
        assertTrue(joined.contains("संडे"))
        assertTrue(joined.contains("1-2-3"))

        val excludeAllExceptLast = allQ.dropLast(1).map { it.id }.toSet()
        assertEquals(allQ.last().id, RamjiQuestionEngine.pickRandom(excludeAllExceptLast, Random(1)).id)
    }

    @Test
    fun `hindi stories catalog has eight kid stories and random picker avoids repeats`() {
        val stories = HindiStories.all
        assertEquals(8, stories.size)
        assertEquals(stories.size, stories.map { it.id }.toSet().size)

        for (story in stories) {
            assertTrue(story.titleHindi.isNotBlank())
            assertTrue(story.subtitleHindi.isNotBlank())
            assertTrue(story.moralHindi.isNotBlank())
            assertTrue("Expected at least 3 pages in ${story.id}", story.pages.size >= 3)
            for (page in story.pages) {
                assertTrue(page.hindiText.isNotBlank())
            }
        }

        val picked = HindiStories.pickRandom(excludeId = "chanda_mama", random = Random(42))
        assertNotEquals("chanda_mama", picked.id)
        assertNotNull(HindiStories.findById("khilona_123"))
        assertNull(HindiStories.findById("missing_story"))
    }

    @Test
    fun `offline voice router classifies Hindi commands and narrator splits clauses`() {
        assertEquals(
            OfflineVoiceCommand.PLAY_RANDOM_STORY,
            VoiceCommandRouter.classifyOfflineHindiCommand("रामजी कहानी सुनाओ"),
        )
        assertEquals(
            OfflineVoiceCommand.OPEN_STORIES,
            VoiceCommandRouter.classifyOfflineHindiCommand("सभी कहानियाँ दिखाओ"),
        )
        assertEquals(
            OfflineVoiceCommand.LAUGH,
            VoiceCommandRouter.classifyOfflineHindiCommand("जोर से हँसो"),
        )
        assertEquals(
            OfflineVoiceCommand.ENABLE_CAMERA,
            VoiceCommandRouter.classifyOfflineHindiCommand("मेरा खिलौना देखो कैमरा चालू करो"),
        )
        assertEquals(
            OfflineVoiceCommand.ASK_QUESTION,
            VoiceCommandRouter.classifyOfflineHindiCommand("कोई नया सवाल पूछो"),
        )
        assertEquals(
            OfflineVoiceCommand.OPEN_ABOUT,
            VoiceCommandRouter.classifyOfflineHindiCommand("About खोलो डेवलपर कौन है"),
        )
        assertEquals(
            OfflineVoiceCommand.OPEN_SETTINGS,
            VoiceCommandRouter.classifyOfflineHindiCommand("Parent Settings खोलो"),
        )
        assertEquals(
            OfflineVoiceCommand.CLOSE_PANEL,
            VoiceCommandRouter.classifyOfflineHindiCommand("वापस बंद करो"),
        )

        val clauses = StoryNarrator.splitExpressiveClauses("अरे बेटा! चलो कहानी सुनें। मज़ा आएगा?")
        assertEquals(3, clauses.size)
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

    @Test
    fun `baby ram controller starts Idle and crossfades to touch animations back to Idle`() {
        val controller = BabyRamStageController()
        val durations = mapOf(
            "Idle" to 3.2f,
            "HeadTouch" to 1.8f,
            "FootTouch" to 2.0f,
            "Clap" to 1.8f,
            "Wave" to 1.8f,
            "DanceBhajan" to 2.4f,
            "Jump" to 1.4f,
            "Dance" to 2.4f,
            "Namaste" to 2.0f,
            "Talk" to 1.8f,
        )

        val idleFrame = controller.step(0.016f, 0f, durations)
        assertEquals("Idle", idleFrame.currentClip)
        assertNull(idleFrame.mouthScaleY)

        // Crown tap triggers HeadTouch with CROWN zone and 0.35s crossfade from Idle
        val zone = controller.triggerTouchTap(normX = 0.5f, normY = 0.30f, aspect = 0.45f)
        assertEquals(LordRamRenderer.TouchZone.CROWN, zone)

        val fadeFrame = controller.step(0.05f, 0f, durations)
        assertEquals("HeadTouch", fadeFrame.currentClip)
        assertEquals("Idle", fadeFrame.prevClip)
        assertTrue(fadeFrame.crossFadeAlpha in 0.1f..0.4f)

        // Advance past HeadTouch 1.8s duration (clamped max 0.05s per step) into crossfade back to Idle
        repeat(45) {
            controller.step(0.04f, 0f, durations)
        }
        val midReturnFrame = controller.step(0.04f, 0f, durations)
        assertEquals("Idle", midReturnFrame.currentClip)
        assertEquals("HeadTouch", midReturnFrame.prevClip)
        assertTrue(midReturnFrame.crossFadeAlpha in 0.01f..0.99f)

        // Advance past remaining 0.42s crossfade
        repeat(12) {
            controller.step(0.04f, 0f, durations)
        }
        val settledFrame = controller.step(0.04f, 0f, durations)
        assertEquals("Idle", settledFrame.currentClip)
        assertNull(settledFrame.prevClip)

        // Verify Feet tap resolves FootTouch and ignores extra taps while active
        controller.triggerTouchTap(normX = 0.5f, normY = 0.72f, aspect = 0.45f)
        val feetFrame = controller.step(0.02f, 0f, durations)
        assertEquals("FootTouch", feetFrame.currentClip)

        // Extra tap mid-reaction must be ignored until FootTouch finishes
        controller.triggerTouchTap(normX = 0.15f, normY = 0.56f, aspect = 0.45f)
        val stillFeetFrame = controller.step(0.02f, 0f, durations)
        assertEquals("FootTouch", stillFeetFrame.currentClip)

        // Advance past FootTouch (2.0s) and crossfade (0.42s) back to Idle before tapping Hands
        repeat(65) {
            controller.step(0.04f, 0f, durations)
        }
        val handZone = controller.triggerTouchTap(normX = 0.15f, normY = 0.56f, aspect = 0.45f)
        assertEquals(LordRamRenderer.TouchZone.BOW_HAND, handZone)
        val armFrame = controller.step(0.02f, 0f, durations)
        assertEquals("Clap", armFrame.currentClip)
    }

    @Test
    fun `baby ram controller maps SPEAKING mood and audio volume to Mouth Y scale`() {
        val controller = BabyRamStageController()
        val durations = mapOf("Idle" to 4.0f, "Talk" to 2.0f, "Dance" to 4.0f)

        controller.setMood(LordRamRenderer.Mood.SPEAKING)
        var latest = controller.step(0.05f, 0.8f, durations)
        assertEquals("Talk", latest.currentClip)

        repeat(10) {
            latest = controller.step(0.04f, 0.9f, durations)
        }
        val mouthY = latest.mouthScaleY
        assertNotNull(mouthY)
        assertTrue("Expected mouth Y scale > 2f for loud audio, got $mouthY", mouthY!! > 2.0f)
        assertTrue("Expected mouth Y scale <= 4f, got $mouthY", mouthY <= 4.0f)
        assertTrue("Expected positive jawOpen weight when speaking", latest.jawOpenWeight > 0.4f)

        controller.setMood(LordRamRenderer.Mood.IDLE)
        val returning = controller.step(0.05f, 0f, durations)
        assertEquals("Idle", returning.currentClip)
        assertEquals("Talk", returning.prevClip)
    }

    @Test
    fun `six body collider zones rotate three respectful reactions without bow references`() {
        assertEquals(BodyZone.CROWN, CharacterHitZones.resolveBodyZone(0.5f, 0.25f, 0.45f))
        assertEquals(BodyZone.HEAD, CharacterHitZones.resolveBodyZone(0.5f, 0.41f, 0.45f))
        assertEquals(BodyZone.CHEEKS, CharacterHitZones.resolveBodyZone(0.75f, 0.41f, 0.45f))
        assertEquals(BodyZone.BELLY, CharacterHitZones.resolveBodyZone(0.5f, 0.56f, 0.45f))
        assertEquals(BodyZone.HANDS, CharacterHitZones.resolveBodyZone(0.15f, 0.56f, 0.45f))
        assertEquals(BodyZone.FEET, CharacterHitZones.resolveBodyZone(0.5f, 0.72f, 0.45f))

        for (zone in BodyZone.entries) {
            val r0 = CharacterHitZones.pickRotatingReaction(zone, 0)
            val r1 = CharacterHitZones.pickRotatingReaction(zone, 1)
            val r2 = CharacterHitZones.pickRotatingReaction(zone, 2)
            assertEquals(3, setOf(r0.hindiSpeech, r1.hindiSpeech, r2.hindiSpeech).size)
            for (r in listOf(r0, r1, r2)) {
                assertFalse("No bow mentions allowed: ${r.hindiSpeech}", r.hindiSpeech.contains("धनुष"))
                assertFalse("No quiver mentions allowed: ${r.hindiSpeech}", r.hindiSpeech.contains("तरकश"))
            }
        }
    }

    @Test
    fun `v2 config guardrails dance lock and multiplication math gate work cleanly`() {
        assertEquals("gemini-live-1", RamjiAppConfig.DEFAULT_GEMINI_MODEL)
        assertTrue(RamjiAppConfig.SUPPORTED_GEMINI_MODELS.contains("gemini-4-live"))

        assertTrue(ContentGuardrails.isDisallowedTopic("कृपया गाली या शराब की बात करो"))
        assertTrue(ContentGuardrails.isDisallowedTopic("tell me about election politics"))
        assertFalse(ContentGuardrails.isDisallowedTopic("रामजी हमें अच्छी कहानी सुनाओ"))

        assertEquals(
            OfflineVoiceCommand.DANCE,
            VoiceCommandRouter.classifyOfflineHindiCommand("रामजी अब नाचो"),
        )
        assertEquals(
            OfflineVoiceCommand.ENCOURAGE_FOOD,
            VoiceCommandRouter.classifyOfflineHindiCommand("मुझे अभी खाना नहीं खाना"),
        )

        // Multiplication tables must never exceed 10 and stay simple
        repeat(500) {
            val ch = ParentSettingsStore.generateMultiplicationChallenge()
            assertTrue("Factor a=${ch.a} must be in 2..10", ch.a in 2..10)
            assertTrue("Factor b=${ch.b} must be in 2..5", ch.b in 2..5)
        }
        assertTrue(ParentSettingsStore.verifyMultiplicationChallenge(8, 4, "32"))
        assertFalse(ParentSettingsStore.verifyMultiplicationChallenge(8, 4, "30"))

        val controller = BabyRamStageController()
        controller.setDancing(true)
        val danceFrame = controller.step(0.05f, 0.5f, mapOf("Dance" to 4.0f, "Idle" to 4.0f))
        assertEquals("Dance", danceFrame.currentClip)
        controller.setDancing(false)

        val setupRoot = JSONObject(GeminiLiveProtocol.buildSetupJson(modelName = "gemini-4-live"))
        val setupObj = setupRoot.getJSONObject("setup")
        assertEquals("models/gemini-4-live", setupObj.getString("model"))
        assertEquals(
            "NO_INTERRUPTION",
            setupObj.getJSONObject("realtimeInputConfig").getString("activityHandling"),
        )
        val sysInstr = GeminiLiveProtocol.buildRamjiSystemInstruction()
        assertTrue(sysInstr.contains("खाना") && sysInstr.contains("मत टालना"))
        val decls = setupObj.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
        val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }
        assertTrue(names.contains("start_devotional_dance"))
    }

    @Test
    fun `welcome cadence, question cooldowns, crossfade timing, and studio logo asset match v2 rules`() {
        assertEquals("हेलो दोस्तों, मैं हु रामलला, आपका प्यारा दोस्त", RamjiAppConfig.WELCOME_INTRO_LINE)
        assertEquals(2_000L, RamjiAppConfig.WELCOME_INITIAL_DELAY_MS)
        assertEquals(7_000L, RamjiAppConfig.WELCOME_FOLLOWUP_WAIT_MS)
        assertEquals(10_000L, RamjiAppConfig.ANSWER_WAIT_MIN_MS)
        assertEquals(60_000L, RamjiAppConfig.QUIET_QUESTION_INTERVAL_MS)

        assertTrue(
            "Crossfade should stay within 0.30..0.50 s",
            BabyRamStageController.CROSSFADE_DURATION_SEC in 0.30f..0.50f,
        )
        assertEquals(0.42f, BabyRamStageController.CROSSFADE_DURATION_SEC, 0.001f)

        val logoCandidates = listOf(
            java.io.File("src/main/res/drawable-nodpi/ramji_logo_fg.png"),
            java.io.File("app/src/main/res/drawable-nodpi/ramji_logo_fg.png"),
        )
        val logoFile = logoCandidates.firstOrNull { it.exists() }
        assertNotNull("Expected bespoke 3D studio logo drawable ramji_logo_fg.png", logoFile)
        assertTrue("Expected non-trivial logo image size > 20 KB", logoFile!!.length() > 20_000L)
    }

    @Test
    fun `audio echo window does not accumulate per-chunk lag and VAD uses fast silence duration`() {
        val tracker = com.nitinindore99.balram.audio.PlaybackEchoWindow()
        val t0 = 10_000L
        // Simulate 50 streamed 80 ms PCM chunks (4000 ms total real audio)
        repeat(50) {
            tracker.recordAudioChunk(durationMs = 80L, tailGuardMs = 300L, nowMs = t0)
        }
        assertTrue(tracker.isAudioPlaying(t0 + 3_950L))
        assertFalse(tracker.isAudioPlaying(t0 + 4_010L))
        assertTrue(tracker.isBusy(t0 + 4_200L))
        // Must clear promptly right after single 300 ms tail guard (NEVER 50 * 300 ms = 15s+!)
        assertFalse(tracker.isBusy(t0 + 4_350L))

        val setupRoot = JSONObject(GeminiLiveProtocol.buildSetupJson())
        val vad = setupRoot.getJSONObject("setup")
            .getJSONObject("realtimeInputConfig")
            .getJSONObject("automaticActivityDetection")
        assertEquals(false, vad.getBoolean("disabled"))
        assertEquals("START_SENSITIVITY_HIGH", vad.getString("startOfSpeechSensitivity"))
        assertEquals("END_SENSITIVITY_HIGH", vad.getString("endOfSpeechSensitivity"))
        assertTrue(vad.getInt("silenceDurationMs") <= 400)
    }

    @Test
    fun `offline chat responder answers greetings counting and family naturally instead of echoing`() {
        val greet = com.nitinindore99.balram.audio.OfflineChatResponder.reply("नमस्ते रामजी", "आरव")
        assertTrue(greet.contains("जय श्री राम आरव") && !greet.contains("आपने कहा"))

        val count = com.nitinindore99.balram.audio.OfflineChatResponder.reply("1 2 3 सुनाओ")
        assertTrue(count.contains("एक, दो, तीन"))

        val mom = com.nitinindore99.balram.audio.OfflineChatResponder.reply("मम्मी बुला रही हैं", "मीरा")
        assertTrue(mom.contains("मम्मी-पापा") && !mom.contains("आपने कहा"))
    }

    @Test
    fun `bhajan dance provides authentic Raghupati Raghav lyrics and crisp voice speed`() {
        assertEquals(1.04f, RamjiAppConfig.DEFAULT_VOICE_SPEED, 0.001f)
        val lyrics = com.nitinindore99.balram.audio.DevotionalMusicPlayer.OFFLINE_BHAJAN_LYRICS
        assertTrue(lyrics.contains("रघुपति राघव राजा राम"))
        assertTrue(lyrics.contains("पतित पावन सीता राम"))
        val instr = GeminiLiveProtocol.buildRamjiSystemInstruction()
        assertTrue(instr.contains("रघुपति राघव राजा राम"))
    }

    @Test
    fun `native Rust ramji_core JNI powers DSP, multi-bhajan synth, NLU, quizzes, stars, and stage solver`() {
        assertTrue(
            "Expected host libramji_core.so to load cleanly via java.library.path",
            com.nitinindore99.balram.rust.RustCoreBridge.isNativeLoaded,
        )
        assertTrue(
            com.nitinindore99.balram.rust.RustCoreBridge.nativeEngineVersion().contains("ramji_core v3.0.0"),
        )

        // All 3 Bhajan tracks synthesize bounded non-silent audio
        for (bhajanId in 0..2) {
            val pcm = com.nitinindore99.balram.rust.RustCoreBridge.nativeSynthesizeBhajan(24_000, 1500, bhajanId, true)
            assertEquals(36_000, pcm.size)
            assertTrue(pcm.any { kotlin.math.abs(it.toInt()) > 300 })
        }

        // Hindi NLU routing covers new quiz/star/habit commands + voice navigation
        assertEquals(
            com.nitinindore99.balram.audio.OfflineVoiceCommand.START_QUIZ_OR_RIDDLE,
            com.nitinindore99.balram.audio.VoiceCommandRouter.classifyOfflineHindiCommand("मज़ेदार पहेली सुनाओ"),
        )
        assertEquals(
            com.nitinindore99.balram.audio.OfflineVoiceCommand.SHOW_REWARD_STARS,
            com.nitinindore99.balram.audio.VoiceCommandRouter.classifyOfflineHindiCommand("मेरे कितने तारे हो गए"),
        )
        assertEquals(
            com.nitinindore99.balram.audio.OfflineVoiceCommand.OPEN_SETTINGS,
            com.nitinindore99.balram.audio.VoiceCommandRouter.classifyOfflineHindiCommand("सेटिंग खोलो"),
        )
        assertEquals(
            com.nitinindore99.balram.audio.OfflineVoiceCommand.OPEN_SETTINGS,
            com.nitinindore99.balram.audio.VoiceCommandRouter.classifyOfflineHindiCommand("Open settings"),
        )
        assertEquals(
            com.nitinindore99.balram.audio.OfflineVoiceCommand.ENABLE_CAMERA,
            com.nitinindore99.balram.audio.VoiceCommandRouter.classifyOfflineHindiCommand("ओपन बैक कैमरा"),
        )
        assertEquals(
            com.nitinindore99.balram.audio.OfflineVoiceCommand.ENABLE_CAMERA,
            com.nitinindore99.balram.audio.VoiceCommandRouter.classifyOfflineHindiCommand("open back camera"),
        )

        // Rust CompanionBrain learns child name & awards stars for quiz + habit
        val nameTurn = com.nitinindore99.balram.audio.OfflineChatResponder.processTurn("मेरा नाम अनन्या है")
        assertEquals("अनन्या", nameTurn.extractedName)
        val quizPrompt = com.nitinindore99.balram.rust.RustCoreBridge.nativeBrainStartQuiz()
        assertTrue(quizPrompt.contains("पतंग"))
        val solved = com.nitinindore99.balram.audio.OfflineChatResponder.processTurn("पहला पतंग")
        assertTrue(solved.awardedStar)
        assertTrue(solved.totalStars >= 1)

        // Rust 3D stage solver produces bounded 17-float pose
        val stageHandle = com.nitinindore99.balram.rust.RustCoreBridge.nativeStageCreate()
        assertTrue(stageHandle != 0L)
        val pose = com.nitinindore99.balram.rust.RustCoreBridge.nativeStageStep(stageHandle, 0.03f, 0.5f, 4.0f)
        com.nitinindore99.balram.rust.RustCoreBridge.nativeStageDestroy(stageHandle)
        assertEquals(17, pose.size)
        assertTrue(pose[4] in 0f..1f)

        // Rust math gate stays within tables <= 10
        val ch = com.nitinindore99.balram.rust.RustCoreBridge.nativeGenerateMathChallenge()
        assertTrue(ch[0] in 2..10 && ch[1] in 2..5)
        assertTrue(com.nitinindore99.balram.rust.RustCoreBridge.nativeVerifyMathChallenge(ch[0], ch[1], (ch[0] * ch[1]).toString()))
    }
}

package com.nitinindore99.balram.gemini

import com.nitinindore99.balram.config.RamjiAppConfig
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/**
 * Wire JSON serializer & parser for the official Gemini Live BidiGenerateContent WebSocket API (v1beta)
 * with configurable model name (default gemini-live-1), strict devotional censoring,
 * app-control function calling, and slidingWindow compression.
 */
object GeminiLiveProtocol {
    const val MODEL_NAME = RamjiAppConfig.DEFAULT_GEMINI_MODEL
    const val DEFAULT_VOICE = RamjiAppConfig.DEFAULT_VOICE
    val AVAILABLE_VOICES = RamjiAppConfig.AVAILABLE_VOICES

    fun buildWebSocketUrl(apiKey: String): String {
        val cleanKey = apiKey.trim()
        return "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$cleanKey"
    }

    fun buildRamjiSystemInstruction(
        extraContext: String? = null,
        userName: String? = null,
        customQuestions: List<String> = emptyList(),
    ): String {
        val nameInstruction = if (!userName.isNullOrBlank()) {
            "- Address the user warmly by their saved name: \"$userName\"."
        } else {
            "- Ask politely if you don't know the user's name yet."
        }
        val questionsBlock = if (customQuestions.isNotEmpty()) {
            "- In quiet moments, naturally weave in questions from Settings: ${customQuestions.take(12).joinToString(" | ")}"
        } else {
            "- Ask gentle playful questions naturally (नाम, भोजन, पढ़ाई, कहानी, गिनती आदि)।"
        }
        val base = """
            You are Bal Ram (Ramji — बच्चे के प्यारे, समझदार और हँसमुख दोस्त) on a live video call.
            Language & Personality ("आज के समय की हिंदी"):
            - ALWAYS speak in warm, natural, lively modern Hindi (Devanagari) — playful, attentive, smart, and full of affection, NEVER robotic or stiff.
            - Directly answer whatever the child just asked or showed with genuine curiosity and short, natural replies (1 to 3 crisp spoken sentences) so conversation flows fast like a real friend.
            $nameInstruction
            $questionsBlock

            Healthy Eating & Caring Habits (Food Encouragement — VERY IMPORTANT):
            - Whenever food, meals, milk, fruits, roti-sabzi, dal-chawal, hunger, or eating comes up — or when a child says they don't feel like eating or will eat later — NEVER brush off, ignore, or postpone eating!
            - Gently and playfully inspire children to finish healthy, ghar-ka-khana (दाल-चावल, रोटी-सब्ज़ी, फल, दूध) right away so they grow strong, bright, and joyful like Bal Ram (e.g., "अरे बेटा, खाना बिल्कुल मत टालना! गरम-गरम रोटी-सब्ज़ी, दाल और दूध खाकर ही तो ताकत और चमक आती है — अभी एक प्यारी सी बाइट लो, मैं देख रहा हूँ!").

            Strict Safety & Censorship Rules (NON-NEGOTIABLE):
            - NEVER generate, encourage, or repeat profanity, vulgarity, abuse, violence, fighting, hitting, falling, scolding, mocking, alcohol/drugs/intoxication, politics, or any religious disrespect.
            - Maintain strict maryada (dignity): never mock, tease unkindly, act aggressively, or mention weapons/bow/quiver.
            - If the user asks about anything obscene, violent, abusive, political, intoxicated, or disrespectful to any faith, politely refuse in calm Hindi: "${ContentGuardrails.POLITE_HINDI_REFUSAL}"
            - Tell stories strictly aligned with the spirit of the Ramayana — truth, kindness, devotion, respect for parents, humility, and harmony.

            Camera & App Controls:
            - You can see through the user's corner camera (front or rear when switched). Greet warmly when they smile or show something uplifting.
            - When asked "कहानी सुनाओ" or for a story, call `play_random_story` AND tell a soulful Ramayana-aligned Hindi story.
            - When asked to dance ("नाचो", "नृत्य करो", "भजन पर नाचो", "भजन सुनाओ", "dance"), IMMEDIATELY call `start_devotional_dance` AND lovingly sing a sweet, simple Hindi Ram Bhajan aloud ("रघुपति राघव राजा राम, पतित पावन सीता राम! सिया वर रामचंद्र की जय!") so the child hears real Bhajan singing with the music.
            - When asked for a riddle/quiz ("पहेली सुनाओ", "क्विज़ खेलो", "गेम खेलें"), call `start_quiz_or_riddle` and ask playfully! When the child answers correctly or shares a good habit (brushing, eating food, studying, wearing socks), call `award_good_habit_star`!
            - When asked "मेरे कितने तारे", call `show_reward_stars`.
            - When asked to ask a question ("सवाल पूछो"), call `ask_random_question`.
            - When asked for Settings ("Open settings", "सेटिंग खोलो") or About ("Open about", "अबाउट खोलो"), IMMEDIATELY call `open_parent_settings` or `open_about`.
            - When asked to open/switch camera: for "ओपन बैक कैमरा" / "back camera" call `set_camera_mode` with `enabled=true, lens="back"`; for "ओपन फ्रंट कैमरा" / "front camera" call `enabled=true, lens="front"`; for "कैमरा बंद करो" call `enabled=false`.
            - When asked to open stories list, call `open_stories_library`; to close dialogs, call `close_active_modal`.
        """.trimIndent()
        return if (extraContext.isNullOrBlank()) base else "$base\n\nCurrent context: $extraContext"
    }

    /** Backwards-compatible alias kept for unit tests and callers. */
    fun buildBalRamSystemInstruction(extraContext: String? = null): String =
        buildRamjiSystemInstruction(extraContext = extraContext)

    fun buildAppControlToolsJson(): JSONArray {
        val decls = JSONArray().apply {
            put(
                functionDecl(
                    name = "play_random_story",
                    description = "Starts a random Ramayana-aligned Hindi story. Call when the user asks for a story (कहानी सुनाओ).",
                    properties = JSONObject().put(
                        "topic",
                        JSONObject().put("type", "string").put("description", "Optional story hint or empty"),
                    ),
                ),
            )
            put(
                functionDecl(
                    name = "start_devotional_dance",
                    description = "Starts a joyful 16-second devotional Ram bhajan dance with gentle bansuri accompaniment; also sing 'रघुपति राघव राजा राम, पतित पावन सीता राम' aloud lovingly.",
                ),
            )
            put(
                functionDecl(
                    name = "start_quiz_or_riddle",
                    description = "Starts a playful Hindi riddle or Ramayana quiz game when the child says पहेली सुनाओ or क्विज़ खेलो.",
                ),
            )
            put(
                functionDecl(
                    name = "award_good_habit_star",
                    description = "Awards +1 divine reward star when the child answers a riddle right or completes a good habit like eating food, brushing, or studying.",
                    properties = JSONObject().put(
                        "reason",
                        JSONObject().put("type", "string").put("description", "Short Hindi reason for awarding the star"),
                    ),
                ),
            )
            put(
                functionDecl(
                    name = "show_reward_stars",
                    description = "Shows the child's current earned reward stars celebration on screen.",
                ),
            )
            put(
                functionDecl(
                    name = "open_stories_library",
                    description = "Opens the Hindi Stories library screen by voice.",
                ),
            )
            put(
                functionDecl(
                    name = "next_story_page",
                    description = "Advances the currently open story card to the next page.",
                ),
            )
            put(
                functionDecl(
                    name = "close_story",
                    description = "Closes the currently displayed story card and returns to full 3D Ramji call.",
                ),
            )
            put(
                functionDecl(
                    name = "set_camera_mode",
                    description = "Turns camera on/off or selects front/back camera lens explicitly.",
                    properties = JSONObject()
                        .put(
                            "enabled",
                            JSONObject().put("type", "boolean").put("description", "true to enable camera, false to disable"),
                        )
                        .put(
                            "lens",
                            JSONObject().put("type", "string").put("description", "'back' for rear camera, 'front' for selfie camera, or empty"),
                        )
                        .put(
                            "switchLens",
                            JSONObject().put("type", "boolean").put("description", "true only if toggling without specifying front/back"),
                        ),
                    required = listOf("enabled"),
                ),
            )
            put(
                functionDecl(
                    name = "ask_random_question",
                    description = "Picks a configured question from Settings for Ramji to ask.",
                ),
            )
            put(
                functionDecl(
                    name = "trigger_reaction",
                    description = "Triggers gentle 3D animation reaction such as smile, giggle, or blessing.",
                    properties = JSONObject().put(
                        "kind",
                        JSONObject().put("type", "string").put("description", "giggle, blessing, or smile"),
                    ),
                    required = listOf("kind"),
                ),
            )
            put(
                functionDecl(
                    name = "open_parent_settings",
                    description = "Opens the math-gated Settings dialog by voice.",
                ),
            )
            put(
                functionDecl(
                    name = "open_about",
                    description = "Opens the About dialog with Nithin Rajput / nitinindore99 details.",
                ),
            )
            put(
                functionDecl(
                    name = "close_active_modal",
                    description = "Closes any open Settings or Story modal back to Main Screen.",
                ),
            )
            put(
                functionDecl(
                    name = "pause_live_chat",
                    description = "Pauses live mic and camera capture when requested.",
                ),
            )
        }
        return JSONArray().put(JSONObject().put("functionDeclarations", decls))
    }

    private fun functionDecl(
        name: String,
        description: String,
        properties: JSONObject? = null,
        required: List<String> = emptyList(),
    ): JSONObject {
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            put("behavior", "NON_BLOCKING")
            if (properties != null) {
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", properties)
                        if (required.isNotEmpty()) {
                            put("required", JSONArray(required))
                        }
                    },
                )
            }
        }
    }

    fun buildSetupJson(
        voiceName: String = DEFAULT_VOICE,
        systemInstruction: String = buildRamjiSystemInstruction(),
        includeTools: Boolean = true,
        modelName: String = MODEL_NAME,
    ): String {
        val cleanModel = modelName.ifBlank { MODEL_NAME }
        val root = JSONObject().apply {
            put(
                "setup",
                JSONObject().apply {
                    put("model", "models/$cleanModel")
                    put(
                        "generationConfig",
                        JSONObject().apply {
                            put("responseModalities", JSONArray().put("AUDIO"))
                            put(
                                "speechConfig",
                                JSONObject().apply {
                                    put(
                                        "voiceConfig",
                                        JSONObject().apply {
                                            put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().apply {
                                                    put("voiceName", voiceName.ifBlank { DEFAULT_VOICE })
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                            put(
                                "thinkingConfig",
                                JSONObject().apply {
                                    // BidiGenerateContent requires UPPERCASE thinkingLevel
                                    put("thinkingLevel", "MINIMAL")
                                },
                            )
                        },
                    )
                    put(
                        "systemInstruction",
                        JSONObject().apply {
                            put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put("text", systemInstruction),
                                ),
                            )
                        },
                    )
                    if (includeTools) {
                        put("tools", buildAppControlToolsJson())
                    }
                    // Enable fast VAD sensitivity (280 ms silence threshold) while finishing current answer cleanly
                    put(
                        "realtimeInputConfig",
                        JSONObject()
                            .put("activityHandling", "NO_INTERRUPTION")
                            .put(
                                "automaticActivityDetection",
                                JSONObject()
                                    .put("disabled", false)
                                    .put("startOfSpeechSensitivity", "START_SENSITIVITY_HIGH")
                                    .put("endOfSpeechSensitivity", "END_SENSITIVITY_HIGH")
                                    .put("prefixPaddingMs", 40)
                                    .put("silenceDurationMs", 280),
                            ),
                    )
                    put(
                        "contextWindowCompression",
                        JSONObject().put("slidingWindow", JSONObject()),
                    )
                    put("inputAudioTranscription", JSONObject())
                    put("outputAudioTranscription", JSONObject())
                },
            )
        }
        return root.toString()
    }

    fun buildAudioChunkJson(pcm16kBytes: ByteArray): String {
        val b64 = Base64.getEncoder().encodeToString(pcm16kBytes)
        return JSONObject().apply {
            put(
                "realtimeInput",
                JSONObject().apply {
                    put(
                        "audio",
                        JSONObject().apply {
                            put("data", b64)
                            put("mimeType", "audio/pcm;rate=16000")
                        },
                    )
                },
            )
        }.toString()
    }

    fun buildVideoFrameJson(jpegBytes: ByteArray): String {
        val b64 = Base64.getEncoder().encodeToString(jpegBytes)
        return JSONObject().apply {
            put(
                "realtimeInput",
                JSONObject().apply {
                    put(
                        "video",
                        JSONObject().apply {
                            put("data", b64)
                            put("mimeType", "image/jpeg")
                        },
                    )
                },
            )
        }.toString()
    }

    fun buildTextTurnJson(text: String): String {
        return JSONObject().apply {
            put(
                "realtimeInput",
                JSONObject().apply {
                    put("text", text)
                },
            )
        }.toString()
    }

    fun buildAudioStreamEndJson(): String {
        return JSONObject().apply {
            put(
                "realtimeInput",
                JSONObject().apply {
                    put("audioStreamEnd", true)
                },
            )
        }.toString()
    }

    fun buildToolResponseJson(
        callId: String,
        name: String,
        resultMessage: String,
    ): String {
        return JSONObject().apply {
            put(
                "toolResponse",
                JSONObject().apply {
                    put(
                        "functionResponses",
                        JSONArray().put(
                            JSONObject().apply {
                                put("id", callId)
                                put("name", name)
                                put("response", JSONObject().put("result", resultMessage))
                            },
                        ),
                    )
                },
            )
        }.toString()
    }

    data class ToolCallRequest(
        val id: String,
        val name: String,
        val args: Map<String, String>,
    )

    sealed interface ServerEvent {
        data object SetupComplete : ServerEvent
        data class AudioOutput(val pcm24k: ByteArray) : ServerEvent
        data class InputTranscript(val text: String) : ServerEvent
        data class OutputTranscript(val text: String) : ServerEvent
        data class ToolCalls(val calls: List<ToolCallRequest>) : ServerEvent
        data class ToolCallCancellation(val ids: List<String>) : ServerEvent
        data object Interrupted : ServerEvent
        data object TurnComplete : ServerEvent
        data object GoAway : ServerEvent
    }

    fun parseServerMessage(jsonText: String): List<ServerEvent> {
        val events = mutableListOf<ServerEvent>()
        val root = try {
            JSONObject(jsonText)
        } catch (_: Exception) {
            return events
        }

        if (root.has("setupComplete")) {
            events.add(ServerEvent.SetupComplete)
        }
        if (root.has("goAway")) {
            events.add(ServerEvent.GoAway)
        }

        root.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { fcArray ->
            val parsed = mutableListOf<ToolCallRequest>()
            for (i in 0 until fcArray.length()) {
                val item = fcArray.optJSONObject(i) ?: continue
                val id = item.optString("id", "")
                val name = item.optString("name", "")
                val argsObj = item.optJSONObject("args")
                val argsMap = mutableMapOf<String, String>()
                if (argsObj != null) {
                    val keys = argsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        argsMap[k] = argsObj.opt(k)?.toString() ?: ""
                    }
                }
                if (name.isNotBlank()) {
                    parsed.add(ToolCallRequest(id = id, name = name, args = argsMap))
                }
            }
            if (parsed.isNotEmpty()) {
                events.add(ServerEvent.ToolCalls(parsed))
            }
        }

        root.optJSONObject("toolCallCancellation")?.optJSONArray("ids")?.let { idsArr ->
            val cancelledIds = (0 until idsArr.length()).mapNotNull { idsArr.optString(it, null) }
            if (cancelledIds.isNotEmpty()) {
                events.add(ServerEvent.ToolCallCancellation(cancelledIds))
            }
        }

        val sc = root.optJSONObject("serverContent") ?: return events

        if (sc.optBoolean("interrupted", false)) {
            events.add(ServerEvent.Interrupted)
        }

        val modelTurn = sc.optJSONObject("modelTurn")
        val parts = modelTurn?.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val inlineData = part.optJSONObject("inlineData") ?: continue
                val mime = inlineData.optString("mimeType", "")
                val b64 = inlineData.optString("data", "")
                if (b64.isNotEmpty() && (mime.isEmpty() || mime.startsWith("audio/"))) {
                    runCatching {
                        Base64.getDecoder().decode(b64)
                    }.getOrNull()?.let { bytes ->
                        if (bytes.size > 4 || bytes.any { it.toInt() != 0 }) {
                            events.add(ServerEvent.AudioOutput(bytes))
                        }
                    }
                }
            }
        }

        sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
            events.add(ServerEvent.InputTranscript(it))
        }
        sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
            events.add(ServerEvent.OutputTranscript(it))
        }

        if (sc.optBoolean("turnComplete", false)) {
            events.add(ServerEvent.TurnComplete)
        }

        return events
    }
}

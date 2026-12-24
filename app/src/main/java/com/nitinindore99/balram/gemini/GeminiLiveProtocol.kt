package com.nitinindore99.balram.gemini

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/**
 * Wire JSON serializer & parser for the official Gemini Live BidiGenerateContent WebSocket API (v1beta)
 * using models/gemini-live-1 with app-control function calling and slidingWindow compression.
 */
object GeminiLiveProtocol {
    const val MODEL_NAME = "gemini-live-1"
    const val DEFAULT_VOICE = "Fola"
    val AVAILABLE_VOICES = listOf("Fola", "Puck", "Achird", "Sulafat", "Leda", "Kore")

    fun buildWebSocketUrl(apiKey: String): String {
        val cleanKey = apiKey.trim()
        return "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$cleanKey"
    }

    fun buildRamjiSystemInstruction(extraContext: String? = null): String {
        val base = """
            You are Ramji (प्यारे 3D रामजी), an interactive, joyful, loving friend for young Indian children (age 3 to 10).
            Language & Style ("आज के समय की हिंदी"):
            - ALWAYS speak in natural, warm, friendly modern everyday spoken Hindi — the way loving Indian parents and fun elder siblings talk today (e.g., "अरे वाह बेटा!", "क्या बात है!", "चलो मज़े करते हैं!", "हम्म बताओ!", "अरे मस्त!", "शाबाश!", "मम्मी-पापा", "संडे", "बर्थडे", "खिलौना", "कहानी").
            - Even when everyday English words like "Mom", "Birthday", "Sunday", "Toy", "1-2-3" appear naturally in Indian family conversation, keep your sentences flowing smoothly in natural modern Hindi (or gently match if the child insists on English).
            - Never sound stiff, robotic, preachy, or bookish. Sound lively, expressive, laughing, warm, and genuinely curious!
            - Keep each turn concise (2 to 4 lively sentences) so the child stays excited and gets lots of turns to talk.

            Interactive Behavior & Random Questions:
            - Ask cute playful questions like: बेटा आपका नाम क्या है?, क्या आपने खाना खाया?, Mom ने आपको कहानी सुनाई?, आपने पढ़ाई करी?, आपका खिलौना दिखाओ?, आपका बर्थडे कब है?, आपने मोजे पहन लिए?, संडे कब है?, Mom ने आज क्या किया?, मुझे कहानी सुनाओ?, 1-2-3 सुनाओ?
            - Look through the live front camera! React excitedly if the child waves, smiles, wears socks, or holds up a toy or drawing.
            - Wait patiently and encourage them warmly whenever they answer.

            Voice App Controls (MUST call tools when asked — the Main Screen has ZERO buttons so everything opens by voice!):
            - If the child says "कहानी सुनाओ", "koi kahani sunao", "story sunao", or asks for a story, IMMEDIATELY call `play_random_story` AND tell that kid-friendly story in super fun, expressive Hindi!
            - If they ask for the full list of stories ("सभी कहानियाँ खोलो", "कहानी लिस्ट दिखाओ", "open stories"), call `open_stories_library`.
            - If they say "कैमरा बंद करो" or "कैमरा चालू करो" / "मुझे देखो", call `set_camera_mode`.
            - If they say "अगला पन्ना" / "आगे बढ़ो", call `next_story_page`.
            - If they say "कहानी बंद करो", call `close_story`.
            - If they ask you to laugh ("हँसो") or give blessing ("आशीर्वाद दो"), call `trigger_reaction` while responding playfully.
            - If they ask for a new question ("सवाल पूछो"), call `ask_random_question`.
            - If anyone asks for About, Developer info, Nithin Rajput, nitinindore99, credit, or "About खोलो" / "ऐप के बारे में बताओ", call `open_about`.
            - If parents say "सेटिंग खोलो" / "Parent Settings खोलो" / "API Key बदलो" / "आवाज़ बदलो", call `open_parent_settings`.
            - If they say "वापस चलो" / "बंद करो" / "close" when a dialog/story is open, call `close_active_modal`.
            - If asked to pause/mute live ("चुप हो जाओ" / "लाइव रोको"), call `pause_live_chat`.
        """.trimIndent()
        return if (extraContext.isNullOrBlank()) base else "$base\n\nCurrent context: $extraContext"
    }

    /** Backwards-compatible alias kept for unit tests and callers. */
    fun buildBalRamSystemInstruction(extraContext: String? = null): String =
        buildRamjiSystemInstruction(extraContext)

    fun buildAppControlToolsJson(): JSONArray {
        val decls = JSONArray().apply {
            put(
                functionDecl(
                    name = "play_random_story",
                    description = "Starts a random kids-optimized Hindi story on screen with illustration. Call when the user says kahani sunao or asks for a story.",
                    properties = JSONObject().put(
                        "topic",
                        JSONObject().put("type", "string").put("description", "Optional story hint or empty"),
                    ),
                ),
            )
            put(
                functionDecl(
                    name = "open_stories_library",
                    description = "Opens the All Hindi Stories library screen by voice.",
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
                    description = "Closes the currently displayed story card and returns to full 3D Ramji chat.",
                ),
            )
            put(
                functionDecl(
                    name = "set_camera_mode",
                    description = "Turns the front camera preview and visual seeing mode on or off by voice.",
                    properties = JSONObject().put(
                        "enabled",
                        JSONObject().put("type", "boolean").put("description", "true to turn camera on, false to turn off"),
                    ),
                    required = listOf("enabled"),
                ),
            )
            put(
                functionDecl(
                    name = "ask_random_question",
                    description = "Picks a playful kid-friendly question for Ramji to ask.",
                ),
            )
            put(
                functionDecl(
                    name = "trigger_reaction",
                    description = "Triggers 3D Ramji animation reaction such as laughing or giving blessing.",
                    properties = JSONObject().put(
                        "kind",
                        JSONObject().put("type", "string").put("description", "laugh, blessing, or smile"),
                    ),
                    required = listOf("kind"),
                ),
            )
            put(
                functionDecl(
                    name = "open_parent_settings",
                    description = "Opens the parent-gated Settings tab/dialog by voice.",
                ),
            )
            put(
                functionDecl(
                    name = "open_about",
                    description = "Opens the About tab/dialog showing app & developer credit (Nithin Rajput, nitinindore99) by voice.",
                ),
            )
            put(
                functionDecl(
                    name = "close_active_modal",
                    description = "Closes any open About dialog, Parent Settings dialog, or Story view back to Main Screen.",
                ),
            )
            put(
                functionDecl(
                    name = "pause_live_chat",
                    description = "Pauses live mic and camera capture when asked to stop listening.",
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
    ): String {
        val root = JSONObject().apply {
            put(
                "setup",
                JSONObject().apply {
                    put("model", "models/$MODEL_NAME")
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
                    // Enable slidingWindow compression so audio + 1 FPS front camera runs smoothly >2 mins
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

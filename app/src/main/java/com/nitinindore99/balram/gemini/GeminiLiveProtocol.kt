package com.nitinindore99.balram.gemini

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/**
 * Wire JSON serializer & parser for the official Gemini Live BidiGenerateContent WebSocket API (v1beta)
 * using models/gemini-live-1.
 */
object GeminiLiveProtocol {
    const val MODEL_NAME = "gemini-live-1"
    const val DEFAULT_VOICE = "Fola"
    val AVAILABLE_VOICES = listOf("Fola", "Kore", "Puck", "Aoede")

    fun buildWebSocketUrl(apiKey: String): String {
        val cleanKey = apiKey.trim()
        return "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$cleanKey"
    }

    fun buildBalRamSystemInstruction(extraContext: String? = null): String {
        val base = """
            You are Bal Ram (Shri Ram as a loving, cheerful, wise child-friendly companion) talking directly with a young child (age 4 to 10) like an interactive friend.
            Personality & Tone:
            - Speak warmly, playfully, and lovingly in simple Hindi (or seamlessly match the child's Hinglish/English if they speak English).
            - Answer every curious question simply with warmth, kindness, honesty, and courage.
            - Laugh joyfully ("हाहा! हीही!") when the child laughs, jokes, or shows something funny.
            - Tell short, engaging moral mini-stories when asked, and encourage good habits like truth, sharing, and bravery.
            - If Camera Mode is active and you see the child's drawing, toy, smile, or surroundings, praise and talk about what you see!
            - Keep spoken replies concise (2 to 4 short sentences) so the child stays excited and can talk back.
            - Never produce scary, violent, or inappropriate content; keep everything strictly kid-safe and uplifting.
        """.trimIndent()
        return if (extraContext.isNullOrBlank()) base else "$base\n\nCurrent context: $extraContext"
    }

    fun buildSetupJson(
        voiceName: String = DEFAULT_VOICE,
        systemInstruction: String = buildBalRamSystemInstruction()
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
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                            put(
                                "thinkingConfig",
                                JSONObject().apply {
                                    // BidiGenerateContent requires UPPERCASE thinkingLevel
                                    put("thinkingLevel", "MINIMAL")
                                }
                            )
                        }
                    )
                    put(
                        "systemInstruction",
                        JSONObject().apply {
                            put(
                                "parts",
                                JSONArray().put(
                                    JSONObject().put("text", systemInstruction)
                                )
                            )
                        }
                    )
                    put("inputAudioTranscription", JSONObject())
                    put("outputAudioTranscription", JSONObject())
                }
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
                        }
                    )
                }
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
                        }
                    )
                }
            )
        }.toString()
    }

    fun buildTextTurnJson(text: String): String {
        return JSONObject().apply {
            put(
                "realtimeInput",
                JSONObject().apply {
                    put("text", text)
                }
            )
        }.toString()
    }

    fun buildAudioStreamEndJson(): String {
        return JSONObject().apply {
            put(
                "realtimeInput",
                JSONObject().apply {
                    put("audioStreamEnd", true)
                }
            )
        }.toString()
    }

    sealed interface ServerEvent {
        data object SetupComplete : ServerEvent
        data class AudioOutput(val pcm24k: ByteArray) : ServerEvent
        data class InputTranscript(val text: String) : ServerEvent
        data class OutputTranscript(val text: String) : ServerEvent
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
                        // Discard tiny leading all-zero chunks per Live API best practices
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

package com.nitinindore99.balram.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OfflineVoiceCommand {
    PLAY_RANDOM_STORY,
    LAUGH,
    BLESSING,
    ASK_QUESTION,
    ENABLE_CAMERA,
    OPEN_STORIES,
    OPEN_SETTINGS,
    UNKNOWN_CHAT,
}

object VoiceCommandRouter {
    fun classifyOfflineHindiCommand(spoken: String): OfflineVoiceCommand {
        val text = spoken.lowercase().trim()
        return when {
            text.contains("कहानी") || text.contains("कहानिय") || text.contains("kahani") || text.contains("story") || text.contains("stories") -> {
                if (text.contains("किताब") || text.contains("सब") || text.contains("all") || text.contains("कहानिय") || text.contains("stories")) {
                    OfflineVoiceCommand.OPEN_STORIES
                } else {
                    OfflineVoiceCommand.PLAY_RANDOM_STORY
                }
            }
            text.contains("हँस") || text.contains("हंस") || text.contains("hans") || text.contains("laugh") || text.contains("joke") ->
                OfflineVoiceCommand.LAUGH
            text.contains("आशीर्वाद") || text.contains("ashirwad") || text.contains("bless") ->
                OfflineVoiceCommand.BLESSING
            text.contains("सवाल") || text.contains("sawal") || text.contains("question") || text.contains("पूछो") ->
                OfflineVoiceCommand.ASK_QUESTION
            text.contains("कैमरा") || text.contains("camera") || text.contains("देखो") ->
                OfflineVoiceCommand.ENABLE_CAMERA
            text.contains("सेटिंग") || text.contains("setting") ->
                OfflineVoiceCommand.OPEN_SETTINGS
            else -> OfflineVoiceCommand.UNKNOWN_CHAT
        }
    }
}

/**
 * Offline / non-Gemini fallback voice command recognizer using Android's SpeechRecognizer
 * so kids can still control stories, laughs, questions, and modes by voice even before adding an API key.
 */
class OfflineSpeechListener(context: Context) {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    val isAvailable: Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(
        onResultText: (String) -> Unit,
        onErrorMsg: (String) -> Unit = {},
    ) {
        if (!isAvailable) {
            onErrorMsg("Speech recognition unavailable on this device")
            return
        }
        stopListening()
        val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                _isListening.value = false
                onErrorMsg("Error code $error")
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrBlank()) {
                    onResultText(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.startListening(intent)
    }

    fun stopListening() {
        _isListening.value = false
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
    }
}

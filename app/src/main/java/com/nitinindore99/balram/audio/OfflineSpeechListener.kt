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
    DANCE,
    LAUGH,
    BLESSING,
    ENCOURAGE_FOOD,
    ASK_QUESTION,
    ENABLE_CAMERA,
    OPEN_STORIES,
    OPEN_SETTINGS,
    OPEN_ABOUT,
    CLOSE_PANEL,
    UNKNOWN_CHAT,
}

object VoiceCommandRouter {
    fun classifyOfflineHindiCommand(spoken: String): OfflineVoiceCommand {
        val text = spoken.lowercase().trim()
        return when {
            text.contains("about") || text.contains("अबाउट") || text.contains("एबाउट") ||
                text.contains("डेवलपर") || text.contains("developer") || text.contains("क्रेडिट") ||
                text.contains("credit") || text.contains("बारे में") || text.contains("nithin") ||
                text.contains("नितिन") ->
                OfflineVoiceCommand.OPEN_ABOUT
            text.contains("सेटिंग") || text.contains("setting") || text.contains("api key") ||
                text.contains("आवाज़ बदल") || text.contains("आवाज बदल") ->
                OfflineVoiceCommand.OPEN_SETTINGS
            text.contains("वापस") || text.contains("back") || text.contains("बंद") || text.contains("close") ->
                OfflineVoiceCommand.CLOSE_PANEL
            text.contains("नाच") || text.contains("नृत्य") || text.contains("nacho") || text.contains("dance") ->
                OfflineVoiceCommand.DANCE
            text.contains("कहानी") || text.contains("कहानिय") || text.contains("kahani") ||
                text.contains("story") || text.contains("stories") -> {
                if (text.contains("किताब") || text.contains("सब") || text.contains("लिस्ट") ||
                    text.contains("all") || text.contains("कहानिय") || text.contains("stories")
                ) {
                    OfflineVoiceCommand.OPEN_STORIES
                } else {
                    OfflineVoiceCommand.PLAY_RANDOM_STORY
                }
            }
            text.contains("खाना") || text.contains("भोजन") || text.contains("रोटी") ||
                text.contains("दाल") || text.contains("सब्ज़ी") || text.contains("सब्जी") ||
                text.contains("दूध") || text.contains("भूख") || text.contains("khana") ||
                text.contains("bhojan") || text.contains("food") || text.contains("eat") ->
                OfflineVoiceCommand.ENCOURAGE_FOOD
            text.contains("हँस") || text.contains("हंस") || text.contains("hans") ||
                text.contains("laugh") || text.contains("joke") ->
                OfflineVoiceCommand.LAUGH
            text.contains("आशीर्वाद") || text.contains("ashirwad") || text.contains("bless") ->
                OfflineVoiceCommand.BLESSING
            text.contains("सवाल") || text.contains("sawal") || text.contains("question") || text.contains("पूछो") ->
                OfflineVoiceCommand.ASK_QUESTION
            text.contains("कैमरा") || text.contains("camera") || text.contains("देखो") ->
                OfflineVoiceCommand.ENABLE_CAMERA
            else -> OfflineVoiceCommand.UNKNOWN_CHAT
        }
    }
}

object OfflineChatResponder {
    private val playfulFollowUps = listOf(
        "अरे वाह! यह सुनकर मुझे बहुत मज़ा आया। अब बताओ, एक प्यारी कहानी सुनें या भजन पर नाचें?",
        "हा हा, तुम तो बहुत समझदार हो! अच्छा, आज तुमने खेल में सबसे ज़्यादा क्या मज़ा किया?",
        "कितनी अच्छी बात कही दोस्त! चलो 1-2-3 गिनें या कोई मज़ेदार सवाल पूछूँ?",
        "मुझे तुमसे बात करके बहुत अच्छा लग रहा है! चलो हाथ हिलाओ और मुस्कुराओ!",
    )

    fun reply(spoken: String, userName: String = ""): String {
        val text = spoken.lowercase().trim()
        val callName = if (userName.isBlank()) "दोस्त" else userName
        return when {
            text.contains("नमस्ते") || text.contains("राम राम") || text.contains("जय श्री राम") ||
                text.contains("हेलो") || text.contains("hello") || text.contains("hi") ||
                text.contains("प्रणाम") ->
                "जय श्री राम $callName! मैं रामलला तुम्हारा प्यारा दोस्त — बताओ आज क्या मस्ती करनी है?"

            text.contains("कैसे हो") || text.contains("क्या हाल") || text.contains("how are you") ->
                "मैं तो बिल्कुल खुश और मस्त हूँ $callName! तुम बताओ, आज खूब हँसे और खेले कि नहीं?"

            text.contains("तुम्हारा नाम") || text.contains("कौन हो") ->
                "मैं हूँ रामलला, तुम्हारा प्यारा दोस्त! और मुझे तुम्हारे साथ खेलना और कहानियाँ सुनना बहुत पसंद है!"

            text.contains("मेरा नाम") || text.contains("my name") ->
                "अरे वाह, कितना प्यारा नाम है तुम्हारा! तुम मेरे सबसे अच्छे दोस्त हो!"

            text.contains("क्या कर") ->
                "मैं तो तुम्हारे साथ गपशप कर रहा हूँ $callName! चाहो तो बोलो 'कहानी सुनाओ' या 'रामजी नाचो'!"

            text.contains("गिनती") || text.contains("1 2 3") || text.contains("एक दो तीन") ||
                text.contains("count") ->
                "चलो साथ बोलो — एक, दो, तीन, चार, पाँच, छह, सात, आठ, नौ, दस! शाबाश, बहुत बढ़िया!"

            text.contains("मम्मी") || text.contains("mom") || text.contains("पापा") ||
                text.contains("मम्मा") || text.contains("papa") ->
                "मम्मी-पापा सबसे प्यारे होते हैं! आज उनकी बात मानकर प्यारी सी झप्पी और नमस्ते ज़रूर करना!"

            text.contains("पढ़ाई") || text.contains("स्कूल") || text.contains("होमवर्क") ->
                "शाबाश $callName! थोड़ी पढ़ाई और ढेर सारी मस्ती — दोनों साथ करने से दिमाग़ तेज़ होता है!"

            text.contains("खिलौना") || text.contains("खेल") || text.contains("बैट") ||
                text.contains("गेंद") || text.contains("गुड़िया") ->
                "अरे वाह! मुझे भी खिलौने बहुत अच्छे लगते हैं — खेल खत्म करके खिलौने वापस सही जगह ज़रूर रखना!"

            text.contains("अच्छे") || text.contains("प्यारे") || text.contains("दोस्त") ||
                text.contains("बढ़िया") || text.contains("love") ->
                "तुम भी बहुत प्यारे और अच्छे बच्चे हो $callName! चलो एक साथ खिलखिलाकर हँसते हैं!"

            else -> playfulFollowUps[kotlin.math.abs(text.hashCode()) % playfulFollowUps.size]
        }
    }
}

/**
 * Offline / fallback Hindi SpeechRecognizer loop allowing completely hands-free voice control
 * of stories, settings, about tab, and play modes even when Gemini Live isn't active.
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

package com.nitinindore99.balram.stories

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * Offline Android Text-to-Speech narrator configured for gentle Hindi storytelling.
 * Drives [cadenceEnergy] while speaking so Bal Ram's lips animate warmly even offline.
 */
class StoryNarrator(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cadenceJob: Job? = null
    private var pendingDoneCallback: (() -> Unit)? = null
    private var pendingText: String? = null

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isHindiAvailable = MutableStateFlow(false)
    val isHindiAvailable: StateFlow<Boolean> = _isHindiAvailable.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _cadenceEnergy = MutableStateFlow(0f)
    val cadenceEnergy: StateFlow<Float> = _cadenceEnergy.asStateFlow()

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureEngine()
            } else {
                _isReady.value = false
            }
        }
    }

    private fun configureEngine() {
        val engine = tts ?: return
        val hindi = Locale("hi", "IN")
        val langResult = engine.setLanguage(hindi)
        val hindiSupported = langResult != TextToSpeech.LANG_MISSING_DATA &&
            langResult != TextToSpeech.LANG_NOT_SUPPORTED
        _isHindiAvailable.value = hindiSupported
        if (!hindiSupported) {
            engine.language = Locale.getDefault()
        }

        // Warm, child-friendly storyteller cadence
        engine.setPitch(1.08f)
        engine.setSpeechRate(0.90f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                scope.launch {
                    _isSpeaking.value = true
                    startCadenceAnimation()
                }
            }

            override fun onDone(utteranceId: String?) {
                scope.launch {
                    stopCadenceAnimation()
                    _isSpeaking.value = false
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                }
            }

            @Deprecated("Deprecated in Android API")
            override fun onError(utteranceId: String?) {
                scope.launch {
                    stopCadenceAnimation()
                    _isSpeaking.value = false
                    pendingDoneCallback = null
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                scope.launch {
                    stopCadenceAnimation()
                    _isSpeaking.value = false
                    pendingDoneCallback = null
                }
            }
        })
        _isReady.value = true

        val queued = pendingText
        if (queued != null) {
            pendingText = null
            speakInternal(queued)
        }
    }

    fun speak(
        text: String,
        onDone: (() -> Unit)? = null,
    ) {
        if (text.isBlank()) return
        pendingDoneCallback = onDone
        if (!_isReady.value) {
            pendingText = text
            return
        }
        speakInternal(text)
    }

    private fun speakInternal(text: String) {
        val engine = tts ?: return
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val utteranceId = "balram_tts_${System.currentTimeMillis()}"
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        pendingText = null
        pendingDoneCallback = null
        stopCadenceAnimation()
        _isSpeaking.value = false
        tts?.stop()
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
        scope.cancel()
    }

    private fun startCadenceAnimation() {
        cadenceJob?.cancel()
        cadenceJob = scope.launch {
            var t = 0f
            while (isActive && _isSpeaking.value) {
                // Organic multi-harmonic lip-sync rhythm matching Hindi speech cadence
                val wave = 0.45f + 0.35f * abs(sin(t * 2.4f)) + 0.2f * sin(t * 5.1f)
                _cadenceEnergy.value = wave.coerceIn(0.15f, 0.95f)
                t += 0.16f
                delay(45L)
            }
            _cadenceEnergy.value = 0f
        }
    }

    private fun stopCadenceAnimation() {
        cadenceJob?.cancel()
        cadenceJob = null
        _cadenceEnergy.value = 0f
    }
}

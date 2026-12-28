package com.nitinindore99.balram.stories

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Enhanced offline Hindi narrator that selects the highest-quality neural/studio Hindi voice
 * installed on the device, shapes phrasing with gentle natural pauses, and adds warm musical bell chimes
 * so offline narration sounds expressive rather than robotic TTS.
 */
class StoryNarrator(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cadenceJob: Job? = null
    private var pendingDoneCallback: (() -> Unit)? = null
    private var pendingText: String? = null
    private var pendingPlayIntroChime: Boolean = false
    private var finalUtteranceId: String? = null

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isHindiAvailable = MutableStateFlow(false)
    val isHindiAvailable: StateFlow<Boolean> = _isHindiAvailable.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _cadenceEnergy = MutableStateFlow(0f)
    val cadenceEnergy: StateFlow<Float> = _cadenceEnergy.asStateFlow()

    private var tts: TextToSpeech? = null
    private var speechRateMultiplier: Float = 1.04f

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureEngine()
            } else {
                _isReady.value = false
            }
        }
    }

    fun setVoiceSpeed(speedMultiplier: Float) {
        speechRateMultiplier = speedMultiplier.coerceIn(0.75f, 1.35f)
        tts?.setSpeechRate(speechRateMultiplier)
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
        runCatching {
            engine.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
        }

        // Select the richest, highest-quality natural Hindi voice available on the phone
        runCatching {
            val bestVoice = selectBestHindiVoice(engine.voices.orEmpty())
            if (bestVoice != null) {
                engine.voice = bestVoice
            }
        }

        // Balanced warm storytelling tone honoring configured voice speed
        engine.setPitch(1.03f)
        engine.setSpeechRate(speechRateMultiplier)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                scope.launch {
                    _isSpeaking.value = true
                    startCadenceAnimation()
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null && utteranceId != finalUtteranceId) {
                    return
                }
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
            val chime = pendingPlayIntroChime
            pendingPlayIntroChime = false
            speakInternal(queued, chime)
        }
    }

    private fun selectBestHindiVoice(voices: Set<Voice>): Voice? {
        return voices
            .filter { voice ->
                voice.locale.language.equals("hi", ignoreCase = true) &&
                    !voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }
            .maxWithOrNull(
                compareBy<Voice>(
                    { it.quality },
                    { !it.isNetworkConnectionRequired },
                    { if (it.name.contains("hia", ignoreCase = true) || it.name.contains("hie", ignoreCase = true)) 1 else 0 },
                ),
            )
    }

    fun speak(
        text: String,
        playWarmChime: Boolean = false,
        onDone: (() -> Unit)? = null,
    ) {
        if (text.isBlank()) return
        pendingDoneCallback = onDone
        if (!_isReady.value) {
            pendingText = text
            pendingPlayIntroChime = playWarmChime
            return
        }
        speakInternal(text, playWarmChime)
    }

    private fun speakInternal(text: String, playWarmChime: Boolean) {
        scope.launch {
            if (playWarmChime) {
                playWarmIntroChord()
            }
            val engine = tts ?: return@launch
            val clauses = splitExpressiveClauses(text)
            if (clauses.isEmpty()) return@launch

            val baseId = "ramji_${System.currentTimeMillis()}"
            val finalId = "${baseId}_final"
            finalUtteranceId = finalId

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }

            clauses.forEachIndexed { idx, clause ->
                val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val isLast = idx == clauses.lastIndex
                val uttId = if (isLast) finalId else "${baseId}_$idx"
                engine.speak(clause, queueMode, params, uttId)
                if (!isLast) {
                    engine.playSilentUtterance(45L, TextToSpeech.QUEUE_ADD, "${baseId}_pause_$idx")
                }
            }
        }
    }

    fun stop() {
        pendingText = null
        pendingPlayIntroChime = false
        pendingDoneCallback = null
        finalUtteranceId = null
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

    private suspend fun playWarmIntroChord() = withContext(Dispatchers.IO) {
        val sr = 22050
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f)
        val totalSamples = (sr * 0.42f).toInt()
        val pcm = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toFloat() / sr
            var mix = 0.0
            notes.forEachIndexed { idx, f ->
                val delayT = (t - idx * 0.06f).coerceAtLeast(0f)
                if (t >= idx * 0.06f) {
                    val env = exp(-delayT * 7.5).toFloat() * (1f - exp(-delayT * 120.0).toFloat())
                    mix += sin(2.0 * PI * f * delayT) * env * 0.20
                }
            }
            pcm[i] = (mix * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            delay(360L)
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }

    companion object {
        fun splitExpressiveClauses(text: String): List<String> {
            return text
                .split(Regex("(?<=[।!?\\.])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(text.trim()).filter { it.isNotEmpty() } }
        }
    }
}

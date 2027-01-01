package com.nitinindore99.balram.gemini

import com.nitinindore99.balram.audio.LiveAudioPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.TimeUnit

/**
 * Manages an always-ready Gemini Live (models/gemini-live-1) WebSocket session
 * supporting full-duplex 16kHz/24kHz audio, 1 FPS camera JPEG frames, voice app-control
 * tool calls, idle activity timestamps, and gentle auto-reconnect.
 */
class GeminiLiveClient(
    private val scope: CoroutineScope,
) {
    enum class ConnectionState { DISCONNECTED, CONNECTING, LISTENING, SPEAKING, ERROR }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val audioPipeline = LiveAudioPipeline()

    private val _state = MutableStateFlow(ConnectionState.DISCONNECTED)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _voiceEnergy = MutableStateFlow(0f)
    val voiceEnergy: StateFlow<Float> = _voiceEnergy.asStateFlow()

    private val _userTranscript = MutableStateFlow("")
    val userTranscript: StateFlow<String> = _userTranscript.asStateFlow()

    private val _ramTranscript = MutableStateFlow("")
    val ramTranscript: StateFlow<String> = _ramTranscript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lastActivityAtMs = MutableStateFlow(System.currentTimeMillis())
    val lastActivityAtMs: StateFlow<Long> = _lastActivityAtMs.asStateFlow()

    private val _toolCallEvents = MutableSharedFlow<GeminiLiveProtocol.ToolCallRequest>(
        extraBufferCapacity = 16,
    )
    val toolCallEvents: SharedFlow<GeminiLiveProtocol.ToolCallRequest> = _toolCallEvents.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var captureJob: Job? = null
    private var reconnectJob: Job? = null

    @Volatile
    private var setupReady = false

    @Volatile
    private var desiredConnected = false

    private var lastApiKey: String = ""
    private var lastVoiceName: String = GeminiLiveProtocol.DEFAULT_VOICE
    private var lastModelName: String = GeminiLiveProtocol.MODEL_NAME
    private var lastCustomSystemInstruction: String? = null
    private var lastExtraContext: String? = null
    private var pendingOpeningPrompt: String? = null
    private var reconnectAttempts = 0

    fun connect(
        apiKey: String,
        voiceName: String,
        modelName: String = GeminiLiveProtocol.MODEL_NAME,
        systemInstruction: String? = null,
        extraContext: String? = null,
        openingPrompt: String? = null,
    ) {
        lastApiKey = apiKey.trim()
        lastVoiceName = voiceName
        lastModelName = modelName.ifBlank { GeminiLiveProtocol.MODEL_NAME }
        lastCustomSystemInstruction = systemInstruction
        lastExtraContext = extraContext
        desiredConnected = true
        reconnectAttempts = 0
        reconnectJob?.cancel()
        openSocket(openingPrompt)
    }

    private fun openSocket(openingPrompt: String?) {
        closeSocketOnly()
        _errorMessage.value = null
        _userTranscript.value = ""
        _ramTranscript.value = ""
        _state.value = ConnectionState.CONNECTING
        _lastActivityAtMs.value = System.currentTimeMillis()
        setupReady = false
        pendingOpeningPrompt = openingPrompt

        val req = Request.Builder()
            .url(GeminiLiveProtocol.buildWebSocketUrl(lastApiKey))
            .build()

        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempts = 0
                val sysInstr = lastCustomSystemInstruction
                    ?: GeminiLiveProtocol.buildRamjiSystemInstruction(extraContext = lastExtraContext)
                val setupJson = GeminiLiveProtocol.buildSetupJson(
                    voiceName = lastVoiceName,
                    systemInstruction = sysInstr,
                    modelName = lastModelName,
                )
                webSocket.send(setupJson)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerJson(webSocket, text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleServerJson(webSocket, bytes.utf8())
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val code = response?.code
                val isAuthFailure = code == 400 || code == 401 || code == 403
                _errorMessage.value = t.localizedMessage ?: "Connection failed"
                _state.value = ConnectionState.ERROR
                stopAudioAndCapture()
                if (desiredConnected && !isAuthFailure) {
                    scheduleReconnect()
                } else if (isAuthFailure) {
                    desiredConnected = false
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                stopAudioAndCapture()
                if (desiredConnected && code != 1000 && code != 1007) {
                    scheduleReconnect()
                } else if (_state.value != ConnectionState.ERROR) {
                    _state.value = ConnectionState.DISCONNECTED
                }
            }
        })
    }

    private fun scheduleReconnect() {
        if (!desiredConnected || lastApiKey.isBlank()) return
        if (reconnectAttempts >= 4) return
        reconnectAttempts += 1
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(1800L * reconnectAttempts)
            if (desiredConnected && webSocket == null) {
                openSocket(openingPrompt = null)
            }
        }
    }

    private fun handleServerJson(ws: WebSocket, json: String) {
        val events = GeminiLiveProtocol.parseServerMessage(json)
        for (ev in events) {
            when (ev) {
                GeminiLiveProtocol.ServerEvent.SetupComplete -> {
                    setupReady = true
                    _state.value = ConnectionState.LISTENING
                    _lastActivityAtMs.value = System.currentTimeMillis()
                    audioPipeline.startPlayback()
                    startMicCapture(ws)
                    pendingOpeningPrompt?.let { prompt ->
                        pendingOpeningPrompt = null
                        ws.send(GeminiLiveProtocol.buildTextTurnJson(prompt))
                    }
                }
                is GeminiLiveProtocol.ServerEvent.AudioOutput -> {
                    _state.value = ConnectionState.SPEAKING
                    _lastActivityAtMs.value = System.currentTimeMillis()
                    val rms = audioPipeline.playPcm24k(ev.pcm24k)
                    _voiceEnergy.value = rms
                }
                is GeminiLiveProtocol.ServerEvent.InputTranscript -> {
                    _lastActivityAtMs.value = System.currentTimeMillis()
                    val chunk = ev.text
                    val prev = _userTranscript.value
                    _userTranscript.value = when {
                        prev.isBlank() || prev.length > 180 -> chunk.trimStart()
                        chunk.isBlank() -> prev
                        else -> (prev + chunk).trimStart()
                    }
                }
                is GeminiLiveProtocol.ServerEvent.OutputTranscript -> {
                    _lastActivityAtMs.value = System.currentTimeMillis()
                    val current = _ramTranscript.value
                    _ramTranscript.value = if (current.length > 360) ev.text else (current + ev.text).trimStart()
                }
                is GeminiLiveProtocol.ServerEvent.ToolCalls -> {
                    _lastActivityAtMs.value = System.currentTimeMillis()
                    for (call in ev.calls) {
                        _toolCallEvents.tryEmit(call)
                    }
                }
                is GeminiLiveProtocol.ServerEvent.ToolCallCancellation -> Unit
                GeminiLiveProtocol.ServerEvent.Interrupted -> {
                    // Interruption disabled while answering so Ramji finishes his reply calmly
                    _lastActivityAtMs.value = System.currentTimeMillis()
                }
                GeminiLiveProtocol.ServerEvent.TurnComplete -> {
                    scope.launch(Dispatchers.IO) {
                        while (audioPipeline.isAudioPlaying() && setupReady) {
                            kotlinx.coroutines.delay(35L)
                        }
                        _voiceEnergy.value = 0f
                        _userTranscript.value = ""
                        _lastActivityAtMs.value = System.currentTimeMillis()
                        if (_state.value == ConnectionState.SPEAKING) {
                            _state.value = ConnectionState.LISTENING
                        }
                    }
                }
                GeminiLiveProtocol.ServerEvent.GoAway -> {
                    if (desiredConnected) {
                        scheduleReconnect()
                    } else {
                        disconnect()
                    }
                }
            }
        }
    }

    private fun startMicCapture(ws: WebSocket) {
        captureJob?.cancel()
        captureJob = scope.launch(Dispatchers.IO) {
            var sentStreamEndForPause = false
            audioPipeline.captureMicLoop { pcmBytes, micRms ->
                if (!setupReady) return@captureMicLoop
                val speakerBusy = _state.value == ConnectionState.SPEAKING || audioPipeline.isSpeakerBusy()
                if (speakerBusy) {
                    if (!sentStreamEndForPause) {
                        sentStreamEndForPause = true
                        runCatching { ws.send(GeminiLiveProtocol.buildAudioStreamEndJson()) }
                    }
                } else {
                    sentStreamEndForPause = false
                    if (micRms > 0.10f) {
                        _lastActivityAtMs.value = System.currentTimeMillis()
                    }
                    ws.send(GeminiLiveProtocol.buildAudioChunkJson(pcmBytes))
                }
            }
        }
    }

    fun sendCameraFrame(jpegBytes: ByteArray) {
        if (!setupReady) return
        webSocket?.send(GeminiLiveProtocol.buildVideoFrameJson(jpegBytes))
    }

    fun sendTextPrompt(prompt: String) {
        if (!setupReady) return
        _ramTranscript.value = ""
        _lastActivityAtMs.value = System.currentTimeMillis()
        webSocket?.send(GeminiLiveProtocol.buildTextTurnJson(prompt))
    }

    fun sendToolResponse(callId: String, name: String, resultMessage: String) {
        if (!setupReady) return
        webSocket?.send(GeminiLiveProtocol.buildToolResponseJson(callId, name, resultMessage))
    }

    fun blockMicFor(durationMs: Long) {
        audioPipeline.markExternalPlayback(durationMs)
    }

    private fun stopAudioAndCapture() {
        setupReady = false
        captureJob?.cancel()
        captureJob = null
        audioPipeline.stopCapture()
        audioPipeline.stopPlayback()
        _voiceEnergy.value = 0f
    }

    private fun closeSocketOnly() {
        val ws = webSocket
        webSocket = null
        if (setupReady && ws != null) {
            runCatching { ws.send(GeminiLiveProtocol.buildAudioStreamEndJson()) }
        }
        runCatching { ws?.close(1000, "Session reset") }
        stopAudioAndCapture()
    }

    fun disconnect() {
        desiredConnected = false
        reconnectJob?.cancel()
        reconnectJob = null
        closeSocketOnly()
        if (_state.value != ConnectionState.ERROR) {
            _state.value = ConnectionState.DISCONNECTED
        }
    }
}

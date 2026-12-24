package com.nitinindore99.balram.gemini

import com.nitinindore99.balram.audio.LiveAudioPipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
 * Manages a real-time Gemini Live (models/gemini-live-1) WebSocket session
 * supporting bidirectional 16kHz/24kHz audio, 1 FPS camera JPEG frames, and text prompts.
 */
class GeminiLiveClient(
    private val scope: CoroutineScope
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

    private var webSocket: WebSocket? = null
    private var captureJob: Job? = null
    @Volatile
    private var setupReady = false
    private var pendingOpeningPrompt: String? = null

    fun connect(
        apiKey: String,
        voiceName: String,
        extraContext: String? = null,
        openingPrompt: String? = null
    ) {
        disconnect()
        _errorMessage.value = null
        _userTranscript.value = ""
        _ramTranscript.value = ""
        _state.value = ConnectionState.CONNECTING
        setupReady = false
        pendingOpeningPrompt = openingPrompt

        val req = Request.Builder()
            .url(GeminiLiveProtocol.buildWebSocketUrl(apiKey))
            .build()

        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setupJson = GeminiLiveProtocol.buildSetupJson(
                    voiceName = voiceName,
                    systemInstruction = GeminiLiveProtocol.buildBalRamSystemInstruction(extraContext)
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
                _errorMessage.value = t.localizedMessage ?: "Connection failed"
                _state.value = ConnectionState.ERROR
                stopAudioAndCapture()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (_state.value != ConnectionState.ERROR) {
                    _state.value = ConnectionState.DISCONNECTED
                }
                stopAudioAndCapture()
            }
        })
    }

    private fun handleServerJson(ws: WebSocket, json: String) {
        val events = GeminiLiveProtocol.parseServerMessage(json)
        for (ev in events) {
            when (ev) {
                GeminiLiveProtocol.ServerEvent.SetupComplete -> {
                    setupReady = true
                    _state.value = ConnectionState.LISTENING
                    audioPipeline.startPlayback()
                    startMicCapture(ws)
                    pendingOpeningPrompt?.let { prompt ->
                        pendingOpeningPrompt = null
                        ws.send(GeminiLiveProtocol.buildTextTurnJson(prompt))
                    }
                }
                is GeminiLiveProtocol.ServerEvent.AudioOutput -> {
                    _state.value = ConnectionState.SPEAKING
                    val rms = audioPipeline.playPcm24k(ev.pcm24k)
                    _voiceEnergy.value = rms
                }
                is GeminiLiveProtocol.ServerEvent.InputTranscript -> {
                    _userTranscript.value = ev.text
                }
                is GeminiLiveProtocol.ServerEvent.OutputTranscript -> {
                    _ramTranscript.value = (_ramTranscript.value + ev.text).trimStart()
                }
                GeminiLiveProtocol.ServerEvent.Interrupted -> {
                    audioPipeline.flushPlayback()
                    _voiceEnergy.value = 0f
                    _state.value = ConnectionState.LISTENING
                }
                GeminiLiveProtocol.ServerEvent.TurnComplete -> {
                    _voiceEnergy.value = 0f
                    if (_state.value == ConnectionState.SPEAKING) {
                        _state.value = ConnectionState.LISTENING
                    }
                }
                GeminiLiveProtocol.ServerEvent.GoAway -> {
                    disconnect()
                }
            }
        }
    }

    private fun startMicCapture(ws: WebSocket) {
        captureJob?.cancel()
        captureJob = scope.launch(Dispatchers.IO) {
            audioPipeline.captureMicLoop { pcmBytes, _ ->
                if (setupReady) {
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
        webSocket?.send(GeminiLiveProtocol.buildTextTurnJson(prompt))
    }

    private fun stopAudioAndCapture() {
        setupReady = false
        captureJob?.cancel()
        captureJob = null
        audioPipeline.stopCapture()
        audioPipeline.stopPlayback()
        _voiceEnergy.value = 0f
    }

    fun disconnect() {
        val ws = webSocket
        webSocket = null
        if (setupReady && ws != null) {
            runCatching { ws.send(GeminiLiveProtocol.buildAudioStreamEndJson()) }
        }
        runCatching { ws?.close(1000, "Session ended") }
        stopAudioAndCapture()
        if (_state.value != ConnectionState.ERROR) {
            _state.value = ConnectionState.DISCONNECTED
        }
    }
}

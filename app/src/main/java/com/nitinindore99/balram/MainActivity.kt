package com.nitinindore99.balram

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.balram.audio.DevotionalMusicPlayer
import com.nitinindore99.balram.audio.LiveAudioPipeline
import com.nitinindore99.balram.audio.OfflineChatResponder
import com.nitinindore99.balram.audio.OfflineSpeechListener
import com.nitinindore99.balram.audio.OfflineVoiceCommand
import com.nitinindore99.balram.audio.VoiceCommandRouter
import com.nitinindore99.balram.config.RamjiAppConfig
import com.nitinindore99.balram.gemini.ContentGuardrails
import com.nitinindore99.balram.gemini.GeminiLiveClient
import com.nitinindore99.balram.gemini.GeminiLiveProtocol
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.gemini.RamjiQuestionEngine
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.renderer.RamjiIdolStage
import com.nitinindore99.balram.rust.RustCoreBridge
import com.nitinindore99.balram.stories.HindiStories
import com.nitinindore99.balram.stories.StoryNarrator
import com.nitinindore99.balram.ui.CameraPreviewBox
import com.nitinindore99.balram.ui.ParentSettingsDialog
import com.nitinindore99.balram.ui.StoriesScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime

private enum class ActiveScreen { HOME, STORIES }
private enum class LiveMode { NONE, VOICE, CAMERA }

private val RamjiColorScheme = lightColorScheme(
    primary = Color(0xFFE67E22),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5A3),
    onPrimaryContainer = Color(0xFF4A2105),
    secondary = Color(0xFFD35400),
    onSecondary = Color.White,
    background = Color(0xFFF3B86B),
    onBackground = Color(0xFF3E200B),
    surface = Color(0xFFFFFBF2),
    onSurface = Color(0xFF3E200B),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        applyImmersiveAndKeepScreenOn()
        setContent {
            MaterialTheme(colorScheme = RamjiColorScheme) {
                RamjiApp(activity = this)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveAndKeepScreenOn()
        }
    }

    fun applyImmersiveAndKeepScreenOn() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun RamjiApp(activity: MainActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val settingsStore = remember { ParentSettingsStore(context) }
    val narrator = remember { StoryNarrator(context) }
    val geminiClient = remember { GeminiLiveClient(scope) }
    val offlineSpeech = remember { OfflineSpeechListener(context) }
    val devotionalMusic = remember { DevotionalMusicPlayer() }

    var settingsSnapshot by remember { mutableStateOf(settingsStore.getSnapshot()) }
    LaunchedEffect(settingsSnapshot.voiceSpeed, settingsSnapshot.userName) {
        narrator.setVoiceSpeed(settingsSnapshot.voiceSpeed)
        if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeBrainSetChildName(settingsSnapshot.userName)
        }
    }

    var activeScreen by remember { mutableStateOf(ActiveScreen.HOME) }
    var liveMode by remember { mutableStateOf(LiveMode.NONE) }

    var autoLiveEnabled by remember { mutableStateOf(true) }
    var cameraActive by remember { mutableStateOf(true) }
    var cameraLensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var resumeTick by remember { mutableIntStateOf(0) }

    var hasApiKey by remember { mutableStateOf(settingsStore.hasCustomOrBuildKey()) }
    var isOnline by remember { mutableStateOf(checkNetworkAvailable(context)) }
    var dailyLimitReached by remember { mutableStateOf(settingsStore.isDailyLimitReached()) }

    var showParentSettings by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showNeedKeyDialog by remember { mutableStateOf(false) }
    var promptedMissingKeyOnce by remember { mutableStateOf(false) }

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var camGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var permissionPermanentlyDenied by remember { mutableStateOf(false) }
    var autoRequestedPermsOnce by remember { mutableStateOf(false) }

    var storyStartId by remember { mutableStateOf<String?>(null) }
    var storyAutoPlay by remember { mutableStateOf(false) }
    var lastRandomStoryId by remember { mutableStateOf<String?>(null) }
    var lastAskedQuestionText by remember { mutableStateOf<String?>(null) }
    val askedQuestionsHistory = remember { mutableStateListOf<String>() }

    val appLaunchedAtMs = remember { System.currentTimeMillis() }
    var lastQuestionAskedAtMs by remember { mutableLongStateOf(0L) }
    var lastUserReplyAtMs by remember { mutableLongStateOf(0L) }
    var lastOwnAudioEndedAtMs by remember { mutableLongStateOf(0L) }
    var wasOwnOutputActive by remember { mutableStateOf(false) }
    var welcomePhase by remember { mutableIntStateOf(0) } // 0=pending 2s, 1=greet sent, 2=done
    var offlineRetryTick by remember { mutableIntStateOf(0) }

    var lastToolHandledAtMs by remember { mutableLongStateOf(0L) }
    var lastCameraToggleAtMs by remember { mutableLongStateOf(0L) }
    var lastHandledTranscript by remember { mutableStateOf("") }

    val liveState by geminiClient.state.collectAsState()
    val liveEnergy by geminiClient.voiceEnergy.collectAsState()
    val userTranscript by geminiClient.userTranscript.collectAsState()
    val lastActivityAtMs by geminiClient.lastActivityAtMs.collectAsState()

    val ttsSpeaking by narrator.isSpeaking.collectAsState()
    val ttsEnergy by narrator.cadenceEnergy.collectAsState()
    val offlineListening by offlineSpeech.isListening.collectAsState()
    val isDancing by devotionalMusic.isPlaying.collectAsState()
    val musicEnergy by devotionalMusic.musicEnergy.collectAsState()

    val defaultGreeting = stringResource(R.string.greet_default)
    val crownGreeting = stringResource(R.string.greet_crown)
    val giggleGreeting = stringResource(R.string.greet_giggle)
    val dailyLimitText = stringResource(R.string.daily_limit_reached_hindi)

    var transientMood by remember { mutableStateOf<LordRamRenderer.Mood?>(null) }
    var offlineChimeEnergy by remember { mutableFloatStateOf(0f) }
    var reactionNonce by remember { mutableIntStateOf(0) }
    var starCelebrationVisible by remember { mutableStateOf(false) }
    var starCelebrationNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(starCelebrationNonce) {
        if (starCelebrationNonce > 0) {
            starCelebrationVisible = true
            delay(2_600L)
            starCelebrationVisible = false
        }
    }

    // Block mic & offline speech ONLY when Ramji actually speaks/dances, plus crisp 260ms transition tail
    LaunchedEffect(ttsSpeaking, isDancing, liveState) {
        val nowOwnActive = ttsSpeaking || isDancing || liveState == GeminiLiveClient.ConnectionState.SPEAKING
        if (nowOwnActive) {
            wasOwnOutputActive = true
            geminiClient.blockMicFor(450L)
            offlineSpeech.stopListening()
        } else if (wasOwnOutputActive) {
            wasOwnOutputActive = false
            lastOwnAudioEndedAtMs = System.currentTimeMillis()
            geminiClient.blockMicFor(260L)
        }
    }

    // Live network connectivity observer so offline mode never crashes & shows a gentle Hindi banner
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        var registered = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                isOnline = checkNetworkAvailable(context)
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                isOnline = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }
        if (cm != null) {
            runCatching {
                cm.registerDefaultNetworkCallback(callback)
                registered = true
            }
        }
        onDispose {
            if (cm != null && registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }

    LaunchedEffect(reactionNonce) {
        if (reactionNonce > 0) {
            delay(2800L)
            transientMood = null
            offlineChimeEnergy = 0f
        }
    }

    fun personalizeHindi(message: String): String {
        val name = settingsSnapshot.userName
        return if (name.isBlank()) message else "$name, $message"
    }

    fun stopDevotionalDance() {
        devotionalMusic.stop()
    }

    fun triggerLocalPlay(
        mood: LordRamRenderer.Mood,
        message: String,
        playChime: Boolean = false,
        speakLine: Boolean = true,
        chimeKind: Int = 0,
    ) {
        stopDevotionalDance()
        transientMood = mood
        reactionNonce += 1
        if (playChime) {
            scope.launch {
                offlineChimeEnergy = 0.65f
                LiveAudioPipeline().playJoyfulChime(kind = chimeKind)
                offlineChimeEnergy = 0f
            }
        }
        if (speakLine && liveMode == LiveMode.NONE && message.isNotBlank()) {
            narrator.speak(message)
        }
    }

    fun triggerStarReward(spokenReason: String? = null) {
        val total = settingsStore.addRewardStar()
        settingsSnapshot = settingsStore.getSnapshot()
        starCelebrationNonce += 1
        transientMood = LordRamRenderer.Mood.LAUGHING
        reactionNonce += 1
        scope.launch {
            offlineChimeEnergy = 0.72f
            LiveAudioPipeline().playJoyfulChime(kind = 1)
            offlineChimeEnergy = 0f
        }
        if (liveMode == LiveMode.NONE) {
            val msg = spokenReason ?: personalizeHindi("वाह शाबाश! आपको मिला एक चमकीला दिव्य तारा! कुल तारे: $total!")
            narrator.speak(msg, playWarmChime = false)
        }
    }

    fun celebrateStarsByVoice() {
        val total = settingsStore.getEarnedStars()
        starCelebrationNonce += 1
        transientMood = LordRamRenderer.Mood.BLESSING
        reactionNonce += 1
        scope.launch { LiveAudioPipeline().playJoyfulChime(kind = 1) }
        val msg = personalizeHindi("आपके पास अभी पूरे $total चमकीले दिव्य तारे हैं! ऐसे ही अच्छे काम और पहेलियाँ खेलते रहो!")
        if (liveMode != LiveMode.NONE && isOnline && liveState != GeminiLiveClient.ConnectionState.SPEAKING) {
            geminiClient.sendTextPrompt("खुशी से यह बोलकर शाबाशी दो: '$msg'")
        } else if (liveMode == LiveMode.NONE) {
            narrator.speak(msg, playWarmChime = false)
        }
    }

    fun startVoiceQuizOrRiddle() {
        if (dailyLimitReached) return
        stopDevotionalDance()
        val riddlePrompt = if (RustCoreBridge.isNativeLoaded) {
            RustCoreBridge.nativeBrainStartQuiz()
        } else {
            "पहेली सुनिए! बिना पंख आसमान में उड़ती हूँ, डोर से बंधी लहराती हूँ — बताओ मैं कौन? पहला पतंग, दूसरा मछली, या तीसरा कार?"
        }
        if (liveMode != LiveMode.NONE && isOnline && liveState != GeminiLiveClient.ConnectionState.SPEAKING) {
            geminiClient.sendTextPrompt("उत्साह से बच्चों से यही पहेली/क्विज़ पूछो और जवाब की प्रतीक्षा करो: '$riddlePrompt'")
        } else {
            triggerLocalPlay(
                mood = LordRamRenderer.Mood.SPEAKING,
                message = riddlePrompt,
                playChime = true,
                speakLine = true,
                chimeKind = 2,
            )
        }
    }

    fun startDevotionalDance(fromToolCall: Boolean = false) {
        if (dailyLimitReached) return
        narrator.stop()
        transientMood = LordRamRenderer.Mood.LAUGHING
        reactionNonce += 1
        val bhajanId = devotionalMusic.nextBhajanIndex()
        val lyrics = DevotionalMusicPlayer.BHAJAN_LYRICS_LIST[bhajanId]
        devotionalMusic.startDevotionalDanceMusic(
            musicEnabled = settingsSnapshot.devotionalMusicEnabled,
            durationMs = RamjiAppConfig.DEVOTIONAL_DANCE_MIN_DURATION_MS,
            duckForVocals = true,
            bhajanId = bhajanId,
            onComplete = {
                if (liveMode == LiveMode.NONE) {
                    transientMood = LordRamRenderer.Mood.BLESSING
                    reactionNonce += 1
                }
            },
        )
        if (liveMode == LiveMode.NONE) {
            narrator.speak(lyrics, playWarmChime = false)
        } else if (!fromToolCall && liveState != GeminiLiveClient.ConnectionState.SPEAKING) {
            geminiClient.sendTextPrompt(
                personalizeHindi("अब भजन नृत्य शुरू हो गया है — कृपया मधुर स्वर में यह भजन गाइए: '$lyrics'"),
            )
        }
    }

    fun askNextConfiguredQuestion() {
        if (dailyLimitReached) return
        val pool = settingsSnapshot.customQuestions.ifEmpty {
            RamjiQuestionEngine.questions.map { it.hindiText }
        }
        val unseen = pool.filter { it !in askedQuestionsHistory && it != lastAskedQuestionText }
        val candidates = if (unseen.isNotEmpty()) {
            unseen
        } else {
            askedQuestionsHistory.clear()
            pool.filter { it != lastAskedQuestionText }.ifEmpty { pool }
        }
        val qText = candidates.random()
        lastAskedQuestionText = qText
        askedQuestionsHistory.add(qText)
        lastQuestionAskedAtMs = System.currentTimeMillis()
        if (liveMode != LiveMode.NONE &&
            isOnline &&
            (liveState == GeminiLiveClient.ConnectionState.LISTENING ||
                liveState == GeminiLiveClient.ConnectionState.SPEAKING)
        ) {
            val addressed = personalizeHindi("प्यारी, दोस्ताना और जीवंत हिंदी में यह छोटा सवाल पूछो (और बच्चे के जवाब पर मज़ेदार बात आगे बढ़ाओ): '$qText'")
            geminiClient.sendTextPrompt(addressed)
        } else {
            triggerLocalPlay(
                mood = LordRamRenderer.Mood.SPEAKING,
                message = personalizeHindi(qText),
                playChime = true,
                speakLine = true,
            )
        }
    }

    fun startRandomKidStory(topicHint: String? = null) {
        if (dailyLimitReached) return
        stopDevotionalDance()
        val story = HindiStories.pickRandom(excludeId = lastRandomStoryId)
        lastRandomStoryId = story.id
        if (liveMode != LiveMode.NONE &&
            isOnline &&
            (liveState == GeminiLiveClient.ConnectionState.LISTENING ||
                liveState == GeminiLiveClient.ConnectionState.SPEAKING)
        ) {
            val storyBody = story.pages.joinToString(" ") { it.hindiText }
            val prompt = buildString {
                append("अब शुद्ध, सरल व आदरपूर्ण हिंदी में रामायण की भावना के अनुरूप यह कथा सुनाओ: '${story.titleHindi}'. ")
                if (!topicHint.isNullOrBlank() && !ContentGuardrails.isDisallowedTopic(topicHint)) {
                    append("प्रसंग: $topicHint. ")
                }
                append("कथा पूरी सुनाकर अंत में एक लाइन में सीख बताओ: ${story.moralHindi}. ")
                append("कथा: $storyBody")
            }
            geminiClient.sendTextPrompt(prompt)
        } else {
            geminiClient.disconnect()
            liveMode = LiveMode.NONE
            storyStartId = story.id
            storyAutoPlay = true
            activeScreen = ActiveScreen.STORIES
        }
    }

    fun openStoriesLibraryByVoice() {
        stopDevotionalDance()
        geminiClient.disconnect()
        liveMode = LiveMode.NONE
        narrator.stop()
        storyStartId = null
        storyAutoPlay = false
        activeScreen = ActiveScreen.STORIES
    }

    fun openAboutByVoice() {
        showParentSettings = false
        showAboutDialog = true
        if (liveMode == LiveMode.NONE) {
            narrator.speak("यह रामजी ऐप निथिन राजपूत द्वारा बनाया गया है, गिटहब आईडी nitinindore99 है।")
        }
    }

    fun openParentSettingsByVoice() {
        stopDevotionalDance()
        showAboutDialog = false
        geminiClient.disconnect()
        liveMode = LiveMode.NONE
        showParentSettings = true
    }

    fun handleCameraVoiceOrToolCommand(
        enabled: Boolean = true,
        lens: String = "",
        switchLens: Boolean = false,
        spokenText: String = "",
    ): String {
        val now = System.currentTimeMillis()
        val lower = spokenText.lowercase()
        val explicitBack = lens.equals("back", ignoreCase = true) ||
            lower.contains("बैक") || lower.contains("पीछे") || lower.contains("back") || lower.contains("rear")
        val explicitFront = lens.equals("front", ignoreCase = true) ||
            lower.contains("फ्रंट") || lower.contains("आगे") || lower.contains("front") || lower.contains("selfie")
        val explicitOff = !enabled || lower.contains("बंद") || lower.contains("off") || lower.contains("band")
        val explicitSwitch = switchLens || lower.contains("बदल") || lower.contains("switch") || lower.contains("flip")

        return when {
            explicitOff -> {
                cameraActive = false
                "Camera disabled."
            }
            explicitBack -> {
                if (!camGranted) {
                    showPermissionDialog = true
                    "Requesting camera permission."
                } else {
                    cameraActive = true
                    cameraLensFacing = CameraSelector.LENS_FACING_BACK
                    lastCameraToggleAtMs = now
                    "Back camera enabled."
                }
            }
            explicitFront -> {
                if (!camGranted) {
                    showPermissionDialog = true
                    "Requesting camera permission."
                } else {
                    cameraActive = true
                    cameraLensFacing = CameraSelector.LENS_FACING_FRONT
                    lastCameraToggleAtMs = now
                    "Front camera enabled."
                }
            }
            explicitSwitch -> {
                if (!camGranted) {
                    showPermissionDialog = true
                    "Requesting camera permission."
                } else {
                    if (now - lastCameraToggleAtMs >= 3_500L) {
                        cameraActive = true
                        cameraLensFacing = if (cameraLensFacing == CameraSelector.LENS_FACING_FRONT) {
                            CameraSelector.LENS_FACING_BACK
                        } else {
                            CameraSelector.LENS_FACING_FRONT
                        }
                        lastCameraToggleAtMs = now
                    }
                    "Camera switched cleanly."
                }
            }
            else -> {
                if (!camGranted) {
                    showPermissionDialog = true
                    "Requesting camera permission."
                } else {
                    cameraActive = true
                    "Camera enabled."
                }
            }
        }
    }

    fun startOrRefreshLiveSession(customOpeningPrompt: String? = null) {
        val key = settingsStore.getGeminiApiKey()
        if (key.isBlank() || !micGranted || !isOnline || dailyLimitReached) return
        narrator.stop()
        offlineSpeech.stopListening()
        transientMood = null

        val targetMode = if (camGranted && cameraActive) LiveMode.CAMERA else LiveMode.VOICE
        liveMode = targetMode

        val sysInstr = GeminiLiveProtocol.buildRamjiSystemInstruction(
            userName = settingsSnapshot.userName,
            customQuestions = settingsSnapshot.customQuestions,
        )
        // Never blurt out a random question immediately upon connecting; welcome sequencer handles intro after 2s.
        geminiClient.connect(
            apiKey = key,
            voiceName = settingsSnapshot.selectedVoice,
            modelName = settingsSnapshot.selectedModel,
            systemInstruction = sysInstr,
            openingPrompt = customOpeningPrompt,
        )
    }

    fun pauseLiveSession() {
        autoLiveEnabled = false
        geminiClient.disconnect()
        liveMode = LiveMode.NONE
    }

    val camAndMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        micGranted = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        camGranted = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

        if (micGranted) {
            permissionPermanentlyDenied = false
            autoLiveEnabled = true
            cameraActive = camGranted
            if (settingsStore.hasCustomOrBuildKey() && isOnline && !dailyLimitReached) {
                startOrRefreshLiveSession()
            } else if (!settingsStore.hasCustomOrBuildKey() && !promptedMissingKeyOnce) {
                promptedMissingKeyOnce = true
                showNeedKeyDialog = true
            }
        } else {
            permissionPermanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.RECORD_AUDIO,
            )
            showPermissionDialog = true
        }
    }

    // Request Mic & Camera on initial arrival if not yet granted
    LaunchedEffect(activeScreen, micGranted, camGranted) {
        if (activeScreen == ActiveScreen.HOME && (!micGranted || !camGranted) && !autoRequestedPermsOnce) {
            autoRequestedPermsOnce = true
            camAndMicLauncher.launch(
                arrayOf(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.CAMERA,
                ),
            )
        }
    }

    // Foreground screen wake lock & instant stop of hardware (mic, camera, music) on backgrounding
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    activity.applyImmersiveAndKeepScreenOn()
                    micGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    camGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasApiKey = settingsStore.hasCustomOrBuildKey()
                    isOnline = checkNetworkAvailable(context)
                    settingsSnapshot = settingsStore.getSnapshot()
                    dailyLimitReached = settingsStore.isDailyLimitReached()
                    resumeTick += 1
                }
                Lifecycle.Event.ON_STOP -> {
                    geminiClient.disconnect()
                    liveMode = LiveMode.NONE
                    narrator.stop()
                    offlineSpeech.stopListening()
                    devotionalMusic.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            geminiClient.disconnect()
            narrator.release()
            offlineSpeech.stopListening()
            devotionalMusic.release()
        }
    }

    // Track active screen usage cleanly for configured Daily Time Limit
    LaunchedEffect(activeScreen, showParentSettings, dailyLimitReached, resumeTick) {
        if (activeScreen == ActiveScreen.HOME && !showParentSettings && !dailyLimitReached) {
            while (isActive) {
                delay(5_000L)
                settingsStore.recordForegroundSeconds(5)
                if (settingsStore.isDailyLimitReached()) {
                    dailyLimitReached = true
                    geminiClient.disconnect()
                    liveMode = LiveMode.NONE
                    devotionalMusic.stop()
                    narrator.speak(dailyLimitText)
                    break
                }
            }
        }
    }

    // Automatic Always-On Gemini Live when online, key present, and within daily limit
    LaunchedEffect(
        activeScreen,
        autoLiveEnabled,
        showParentSettings,
        hasApiKey,
        micGranted,
        camGranted,
        isOnline,
        dailyLimitReached,
        resumeTick,
    ) {
        if (activeScreen == ActiveScreen.HOME &&
            autoLiveEnabled &&
            !showParentSettings &&
            hasApiKey &&
            micGranted &&
            isOnline &&
            !dailyLimitReached
        ) {
            if (liveState == GeminiLiveClient.ConnectionState.DISCONNECTED) {
                startOrRefreshLiveSession()
            } else {
                liveMode = if (camGranted && cameraActive) LiveMode.CAMERA else LiveMode.VOICE
            }
        } else if (activeScreen != ActiveScreen.HOME || showParentSettings || !isOnline || dailyLimitReached) {
            geminiClient.disconnect()
            liveMode = LiveMode.NONE
        }
    }

    LaunchedEffect(cameraActive, camGranted, liveMode) {
        if (liveMode != LiveMode.NONE) {
            liveMode = if (camGranted && cameraActive) LiveMode.CAMERA else LiveMode.VOICE
        }
    }

    // Handle Gemini Live voice tool calls cleanly
    LaunchedEffect(geminiClient) {
        geminiClient.toolCallEvents.collect { call ->
            lastToolHandledAtMs = System.currentTimeMillis()
            when (call.name) {
                "play_random_story" -> {
                    val topic = call.args["topic"]
                    startRandomKidStory(topic)
                    geminiClient.sendToolResponse(call.id, call.name, "Started Ramayana-aligned Hindi story.")
                }
                "start_devotional_dance" -> {
                    startDevotionalDance(fromToolCall = true)
                    geminiClient.sendToolResponse(
                        call.id,
                        call.name,
                        "Started 16s devotional Ram bhajan dance with soft bansuri accompaniment. Now lovingly sing 'रघुपति राघव राजा राम, पतित पावन सीता राम' in Hindi!",
                    )
                }
                "start_quiz_or_riddle" -> {
                    startVoiceQuizOrRiddle()
                    geminiClient.sendToolResponse(call.id, call.name, "Asked a fun kid riddle or Ramayana quiz in Hindi.")
                }
                "award_good_habit_star" -> {
                    val reason = call.args["reason"]
                    triggerStarReward(reason)
                    val total = settingsStore.getEarnedStars()
                    geminiClient.sendToolResponse(call.id, call.name, "Awarded 1 divine reward star! Child now has $total stars.")
                }
                "show_reward_stars" -> {
                    celebrateStarsByVoice()
                    geminiClient.sendToolResponse(call.id, call.name, "Celebrated child's total reward stars (${settingsStore.getEarnedStars()}).")
                }
                "open_stories_library" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Opening stories library.")
                    openStoriesLibraryByVoice()
                }
                "next_story_page", "close_story" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Acknowledged.")
                }
                "set_camera_mode" -> {
                    val lens = call.args["lens"].orEmpty()
                    val switchLens = call.args["switchLens"] == "true"
                    val enabled = call.args["enabled"] != "false"
                    val resultMsg = handleCameraVoiceOrToolCommand(
                        enabled = enabled,
                        lens = lens,
                        switchLens = switchLens,
                    )
                    geminiClient.sendToolResponse(call.id, call.name, resultMsg)
                }
                "ask_random_question" -> {
                    askNextConfiguredQuestion()
                    geminiClient.sendToolResponse(call.id, call.name, "Asked configured question.")
                }
                "trigger_reaction" -> {
                    val kind = call.args["kind"] ?: "smile"
                    val mood = when (kind.lowercase()) {
                        "blessing" -> LordRamRenderer.Mood.BLESSING
                        "giggle", "laugh" -> LordRamRenderer.Mood.LAUGHING
                        else -> LordRamRenderer.Mood.IDLE
                    }
                    transientMood = mood
                    reactionNonce += 1
                    geminiClient.sendToolResponse(call.id, call.name, "Played $kind expression.")
                }
                "open_parent_settings" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Opening Settings gate.")
                    openParentSettingsByVoice()
                }
                "open_about" -> {
                    openAboutByVoice()
                    geminiClient.sendToolResponse(call.id, call.name, "Opened About dialog.")
                }
                "close_active_modal" -> {
                    showAboutDialog = false
                    showParentSettings = false
                    showNeedKeyDialog = false
                    geminiClient.sendToolResponse(call.id, call.name, "Closed active modal.")
                }
                "pause_live_chat" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Paused live session.")
                    pauseLiveSession()
                }
                else -> geminiClient.sendToolResponse(call.id, call.name, "Done.")
            }
        }
    }

    // Strict input moderation & voice backup routing on Gemini transcript (never drops UI/Camera commands)
    LaunchedEffect(userTranscript) {
        val text = userTranscript.trim()
        if (text.isBlank() || text == lastHandledTranscript) return@LaunchedEffect

        val now = System.currentTimeMillis()
        val intent = VoiceCommandRouter.classifyOfflineHindiCommand(text)
        val isPriorityNavCommand = intent in setOf(
            OfflineVoiceCommand.OPEN_SETTINGS,
            OfflineVoiceCommand.OPEN_ABOUT,
            OfflineVoiceCommand.OPEN_STORIES,
            OfflineVoiceCommand.ENABLE_CAMERA,
            OfflineVoiceCommand.CLOSE_PANEL,
        )

        if (!isPriorityNavCommand && (
                liveState == GeminiLiveClient.ConnectionState.SPEAKING ||
                    ttsSpeaking ||
                    isDancing ||
                    (now - lastOwnAudioEndedAtMs) < 320L
                )
        ) {
            return@LaunchedEffect
        }
        lastHandledTranscript = text
        lastUserReplyAtMs = now

        if (ContentGuardrails.isDisallowedTopic(text)) {
            geminiClient.sendTextPrompt(
                "उपयोगकर्ता ने अनुचित या अमर्यादित बात कही। अत्यंत विनम्र व शांत स्वर में कहो: '${ContentGuardrails.POLITE_HINDI_REFUSAL}'",
            )
            return@LaunchedEffect
        }

        if (!isPriorityNavCommand && (now - lastToolHandledAtMs < 2000L)) return@LaunchedEffect

        when (intent) {
            OfflineVoiceCommand.DANCE -> startDevotionalDance()
            OfflineVoiceCommand.START_QUIZ_OR_RIDDLE -> startVoiceQuizOrRiddle()
            OfflineVoiceCommand.GOOD_HABIT_CHECK -> triggerStarReward()
            OfflineVoiceCommand.SHOW_REWARD_STARS -> celebrateStarsByVoice()
            OfflineVoiceCommand.OPEN_ABOUT -> openAboutByVoice()
            OfflineVoiceCommand.OPEN_SETTINGS -> openParentSettingsByVoice()
            OfflineVoiceCommand.OPEN_STORIES -> openStoriesLibraryByVoice()
            OfflineVoiceCommand.ENABLE_CAMERA -> {
                handleCameraVoiceOrToolCommand(spokenText = text)
            }
            OfflineVoiceCommand.ENCOURAGE_FOOD -> {
                transientMood = LordRamRenderer.Mood.BLESSING
                reactionNonce += 1
            }
            OfflineVoiceCommand.CLOSE_PANEL -> {
                showAboutDialog = false
                showParentSettings = false
                showNeedKeyDialog = false
            }
            else -> Unit
        }
    }

    // Offline hands-free Hindi speech listener with snappy 250ms restart & automatic retry
    LaunchedEffect(
        activeScreen,
        liveMode,
        liveState,
        micGranted,
        showParentSettings,
        showAboutDialog,
        showPermissionDialog,
        showNeedKeyDialog,
        ttsSpeaking,
        isDancing,
        dailyLimitReached,
        offlineRetryTick,
    ) {
        if (activeScreen == ActiveScreen.HOME &&
            liveMode == LiveMode.NONE &&
            liveState != GeminiLiveClient.ConnectionState.SPEAKING &&
            micGranted &&
            !showParentSettings &&
            !showAboutDialog &&
            !showPermissionDialog &&
            !showNeedKeyDialog &&
            !ttsSpeaking &&
            !isDancing &&
            !dailyLimitReached &&
            offlineSpeech.isAvailable
        ) {
            delay(250L)
            offlineSpeech.startListening(
                onResultText = { spoken ->
                    val now = System.currentTimeMillis()
                    if (ttsSpeaking || isDancing ||
                        liveState == GeminiLiveClient.ConnectionState.SPEAKING ||
                        (now - lastOwnAudioEndedAtMs) < 320L
                    ) {
                        offlineRetryTick += 1
                        return@startListening
                    }
                    lastUserReplyAtMs = now
                    if (ContentGuardrails.isDisallowedTopic(spoken)) {
                        triggerLocalPlay(
                            mood = LordRamRenderer.Mood.BLESSING,
                            message = ContentGuardrails.POLITE_HINDI_REFUSAL,
                            playChime = false,
                        )
                        return@startListening
                    }
                    when (VoiceCommandRouter.classifyOfflineHindiCommand(spoken)) {
                        OfflineVoiceCommand.DANCE -> startDevotionalDance()
                        OfflineVoiceCommand.OPEN_ABOUT -> openAboutByVoice()
                        OfflineVoiceCommand.OPEN_SETTINGS -> openParentSettingsByVoice()
                        OfflineVoiceCommand.CLOSE_PANEL -> {
                            showAboutDialog = false
                            showParentSettings = false
                        }
                        OfflineVoiceCommand.PLAY_RANDOM_STORY -> {
                            if (RustCoreBridge.isNativeLoaded) RustCoreBridge.nativeBrainRecordStory()
                            startRandomKidStory()
                        }
                        OfflineVoiceCommand.OPEN_STORIES -> openStoriesLibraryByVoice()
                        OfflineVoiceCommand.START_QUIZ_OR_RIDDLE -> startVoiceQuizOrRiddle()
                        OfflineVoiceCommand.SHOW_REWARD_STARS -> celebrateStarsByVoice()
                        OfflineVoiceCommand.GOOD_HABIT_CHECK -> {
                            val outcome = OfflineChatResponder.processTurn(spoken, settingsSnapshot.userName)
                            if (outcome.awardedStar) {
                                triggerStarReward(outcome.replyHindi)
                            } else {
                                triggerLocalPlay(
                                    mood = LordRamRenderer.Mood.BLESSING,
                                    message = outcome.replyHindi,
                                    playChime = true,
                                    chimeKind = 1,
                                )
                            }
                        }
                        OfflineVoiceCommand.ENCOURAGE_FOOD -> triggerLocalPlay(
                            mood = LordRamRenderer.Mood.BLESSING,
                            message = personalizeHindi("वाह! खाना कभी मत टालो — अभी ताज़ी रोटी-सब्ज़ी, दाल-चावल और दूध प्यार से खाओ, तभी तो खूब ताकत और मुस्कान आएगी!"),
                            playChime = true,
                        )
                        OfflineVoiceCommand.LAUGH -> triggerLocalPlay(
                            mood = LordRamRenderer.Mood.LAUGHING,
                            message = personalizeHindi(giggleGreeting),
                            playChime = true,
                        )
                        OfflineVoiceCommand.BLESSING -> triggerLocalPlay(
                            mood = LordRamRenderer.Mood.BLESSING,
                            message = personalizeHindi(crownGreeting),
                            playChime = true,
                        )
                        OfflineVoiceCommand.ASK_QUESTION -> askNextConfiguredQuestion()
                        OfflineVoiceCommand.ENABLE_CAMERA -> {
                            handleCameraVoiceOrToolCommand(spokenText = spoken)
                            if (cameraActive && camGranted && hasApiKey && isOnline) {
                                autoLiveEnabled = true
                                startOrRefreshLiveSession()
                            }
                        }
                        OfflineVoiceCommand.NEXT_PAGE -> {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.SPEAKING,
                                message = "जब कहानी खुले तो अगला पन्ना अपने आप आ जाएगा दोस्त!",
                            )
                        }
                        OfflineVoiceCommand.UNKNOWN_CHAT -> {
                            val outcome = OfflineChatResponder.processTurn(spoken, settingsSnapshot.userName)
                            if (outcome.extractedName.isNotBlank()) {
                                settingsStore.saveUserName(outcome.extractedName)
                                settingsSnapshot = settingsStore.getSnapshot()
                            }
                            if (outcome.awardedStar) {
                                triggerStarReward(outcome.replyHindi)
                            } else if (outcome.triggerDance) {
                                startDevotionalDance()
                            } else if (outcome.triggerStory) {
                                startRandomKidStory()
                            } else {
                                val resolvedMood = when (outcome.moodCode) {
                                    3 -> LordRamRenderer.Mood.LAUGHING
                                    4 -> LordRamRenderer.Mood.BLESSING
                                    else -> LordRamRenderer.Mood.SPEAKING
                                }
                                triggerLocalPlay(
                                    mood = resolvedMood,
                                    message = outcome.replyHindi,
                                    playChime = true,
                                )
                            }
                        }
                    }
                    offlineRetryTick += 1
                },
                onErrorMsg = {
                    scope.launch {
                        delay(450L)
                        offlineRetryTick += 1
                    }
                },
            )
        } else {
            offlineSpeech.stopListening()
        }
    }

    // Prompt once on first launch if Mic granted but API key isn't configured yet (only when online)
    LaunchedEffect(activeScreen, micGranted, hasApiKey, isOnline) {
        if (activeScreen == ActiveScreen.HOME && micGranted && !hasApiKey && isOnline && !promptedMissingKeyOnce) {
            promptedMissingKeyOnce = true
            showNeedKeyDialog = true
        }
    }

    // Welcome sequence: Wait 2s from open -> greet dynamically from Rust brain -> wait 7s for reply -> ask 1 question
    LaunchedEffect(
        activeScreen,
        welcomePhase,
        showParentSettings,
        showAboutDialog,
        showPermissionDialog,
        showNeedKeyDialog,
        dailyLimitReached,
        liveMode,
        liveState,
    ) {
        if (activeScreen != ActiveScreen.HOME ||
            showParentSettings ||
            showAboutDialog ||
            showPermissionDialog ||
            showNeedKeyDialog ||
            dailyLimitReached
        ) {
            return@LaunchedEffect
        }
        if (welcomePhase == 0) {
            val remainingMs = (RamjiAppConfig.WELCOME_INITIAL_DELAY_MS - (System.currentTimeMillis() - appLaunchedAtMs))
                .coerceAtLeast(0L)
            if (remainingMs > 0L) delay(remainingMs)
            // Only start welcome if no user speech happened yet
            if (welcomePhase == 0 && lastUserReplyAtMs == 0L) {
                val dynamicWelcome = if (RustCoreBridge.isNativeLoaded) {
                    RustCoreBridge.nativeBrainGetWelcomeLine(LocalTime.now().hour)
                } else {
                    RamjiAppConfig.WELCOME_INTRO_LINE
                }
                if (liveMode != LiveMode.NONE && liveState == GeminiLiveClient.ConnectionState.LISTENING) {
                    geminiClient.sendTextPrompt(
                        "प्यारी मुस्कुराहट के साथ ठीक यही परिचय बोलो: '$dynamicWelcome'",
                    )
                    welcomePhase = 1
                } else if (!hasApiKey || !isOnline) {
                    triggerLocalPlay(
                        mood = LordRamRenderer.Mood.SPEAKING,
                        message = dynamicWelcome,
                        playChime = false,
                        speakLine = true,
                    )
                    welcomePhase = 1
                }
            }
        } else if (welcomePhase == 1) {
            // Wait until welcome greeting finishes playing, then wait 7 seconds for child's reply
            while (ttsSpeaking || liveState == GeminiLiveClient.ConnectionState.SPEAKING) {
                delay(150L)
            }
            val introFinishedAtMs = System.currentTimeMillis()
            delay(RamjiAppConfig.WELCOME_FOLLOWUP_WAIT_MS)
            if (welcomePhase == 1 &&
                lastUserReplyAtMs < introFinishedAtMs &&
                !ttsSpeaking &&
                liveState != GeminiLiveClient.ConnectionState.SPEAKING &&
                !isDancing
            ) {
                welcomePhase = 2
                askNextConfiguredQuestion()
            } else if (lastUserReplyAtMs >= introFinishedAtMs) {
                welcomePhase = 2
            }
        }
    }

    // Strict question pacing: after 1 question, wait >=10s for reply and leave >=60s between unprompted questions
    LaunchedEffect(
        activeScreen,
        welcomePhase,
        liveState,
        lastActivityAtMs,
        showParentSettings,
        showAboutDialog,
        isDancing,
        dailyLimitReached,
        ttsSpeaking,
    ) {
        if (activeScreen == ActiveScreen.HOME &&
            welcomePhase == 2 &&
            !showParentSettings &&
            !showAboutDialog &&
            !isDancing &&
            !ttsSpeaking &&
            !dailyLimitReached &&
            liveMode != LiveMode.NONE &&
            liveState == GeminiLiveClient.ConnectionState.LISTENING
        ) {
            while (isActive) {
                delay(1500L)
                val now = System.currentTimeMillis()
                val sinceQuestionMs = now - lastQuestionAskedAtMs
                val sinceReplyMs = now - lastUserReplyAtMs
                val sinceActivityMs = now - geminiClient.lastActivityAtMs.value
                val sinceOwnSpeechMs = now - lastOwnAudioEndedAtMs
                if (sinceQuestionMs >= RamjiAppConfig.QUIET_QUESTION_INTERVAL_MS &&
                    sinceReplyMs >= RamjiAppConfig.ANSWER_WAIT_MIN_MS &&
                    sinceActivityMs >= RamjiAppConfig.ANSWER_WAIT_MIN_MS &&
                    sinceOwnSpeechMs >= 2000L &&
                    liveMode != LiveMode.NONE &&
                    geminiClient.state.value == GeminiLiveClient.ConnectionState.LISTENING &&
                    !ttsSpeaking &&
                    !isDancing
                ) {
                    askNextConfiguredQuestion()
                    break
                }
            }
        }
    }

    when (activeScreen) {
        ActiveScreen.STORIES -> {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                color = Color(0xFFFFF5DC),
            ) {
                StoriesScreen(
                    narrator = narrator,
                    initialStoryId = storyStartId,
                    autoPlayOnOpen = storyAutoPlay,
                    onBack = {
                        storyStartId = null
                        storyAutoPlay = false
                        activeScreen = ActiveScreen.HOME
                        resumeTick += 1
                    },
                    onTalkAboutStory = { story ->
                        storyStartId = null
                        storyAutoPlay = false
                        activeScreen = ActiveScreen.HOME
                        if (hasApiKey && micGranted && isOnline && !dailyLimitReached) {
                            autoLiveEnabled = true
                            startOrRefreshLiveSession(
                                customOpeningPrompt = "हमने अभी '${story.titleHindi}' कथा सुनी (${story.moralHindi})। सरल प्यारी हिंदी में पूछो कि इस कथा से क्या अच्छा लगा!",
                            )
                        } else {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.BLESSING,
                                message = personalizeHindi("'${story.titleHindi}' कितनी सुंदर कथा थी! सीख: ${story.moralHindi}"),
                                playChime = true,
                            )
                        }
                    },
                )
            }
        }

        ActiveScreen.HOME -> {
            val effectiveMood = when {
                isDancing -> LordRamRenderer.Mood.LAUGHING
                transientMood != null -> transientMood!!
                liveMode != LiveMode.NONE -> when (liveState) {
                    GeminiLiveClient.ConnectionState.LISTENING -> LordRamRenderer.Mood.LISTENING
                    GeminiLiveClient.ConnectionState.SPEAKING -> LordRamRenderer.Mood.SPEAKING
                    else -> LordRamRenderer.Mood.IDLE
                }
                offlineListening -> LordRamRenderer.Mood.LISTENING
                ttsSpeaking -> LordRamRenderer.Mood.SPEAKING
                else -> LordRamRenderer.Mood.IDLE
            }

            val effectiveEnergy = when {
                liveMode != LiveMode.NONE && liveEnergy > 0.01f -> liveEnergy
                ttsSpeaking -> ttsEnergy
                isDancing -> musicEnergy
                else -> offlineChimeEnergy
            }

            val ramjiCd = stringResource(R.string.cd_bal_ram)

            // Strict 0-button, 0-caption full-screen 3D voice-only experience:
            // Full-screen 3D Ramji + unobtrusive corner camera PiP + transient golden star halo on reward.
            // Everything (Stories, Quizzes/Riddles, Bhajan Dance, Camera Switch, Settings, About) opens by voice.
            Box(modifier = Modifier.fillMaxSize()) {
                RamjiIdolStage(
                    mood = effectiveMood,
                    voiceEnergy = effectiveEnergy,
                    isDancing = isDancing,
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = ramjiCd },
                )

                // Corner camera preview PiP (shows whenever camera permission is granted & active)
                val pipBorderColor = if (ttsSpeaking || liveState == GeminiLiveClient.ConnectionState.SPEAKING || isDancing) {
                    Color(0xFFFFD54F) // radiant gold when Ramji speaks, sings, or dances
                } else {
                    Color(0xFF6EE7B7) // soft emerald glow when listening gently to child
                }
                AnimatedVisibility(
                    visible = camGranted && cameraActive && !dailyLimitReached,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .safeDrawingPadding()
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp),
                ) {
                    Card(
                        modifier = Modifier.size(width = 94.dp, height = 126.dp),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(3.dp, pipBorderColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    ) {
                        CameraPreviewBox(
                            onFrameJpeg = { jpeg -> geminiClient.sendCameraFrame(jpeg) },
                            lensFacing = cameraLensFacing,
                            showSwitchButton = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Pure visual golden star burst bloom when child earns a reward star (no text/captions)
                AnimatedVisibility(
                    visible = starCelebrationVisible && !dailyLimitReached,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .safeDrawingPadding()
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC5C2E05),
                        border = BorderStroke(2.dp, Color(0xFFFFD54F)),
                        shadowElevation = 10.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFFFE082),
                            modifier = Modifier
                                .padding(14.dp)
                                .size(34.dp),
                        )
                    }
                }

                // Subtle icon-only offline indicator (zero captions / zero buttons on Home)
                AnimatedVisibility(
                    visible = !isOnline && !dailyLimitReached,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .safeDrawingPadding()
                        .align(Alignment.TopStart)
                        .padding(start = 14.dp, top = 14.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0x883A1E06),
                        border = BorderStroke(1.dp, Color(0x80FFD54F)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = stringResource(R.string.offline_banner_hindi),
                            tint = Color(0xFFFFE082),
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp),
                        )
                    }
                }

                // Peaceful daily time limit overlay (unlockable cleanly via math-gated Settings)
                AnimatedVisibility(
                    visible = dailyLimitReached,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xBF2E1805))
                            .padding(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFFFFF8EC),
                            border = BorderStroke(1.5.dp, Color(0xFFD97706)),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = dailyLimitText,
                                    color = Color(0xFF4A2105),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = { openParentSettingsByVoice() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                ) {
                                    Text(stringResource(R.string.btn_open_parent_settings))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showParentSettings) {
        ParentSettingsDialog(
            store = settingsStore,
            onDismiss = {
                showParentSettings = false
                settingsSnapshot = settingsStore.getSnapshot()
                narrator.setVoiceSpeed(settingsSnapshot.voiceSpeed)
                dailyLimitReached = settingsStore.isDailyLimitReached()
                resumeTick += 1
            },
            onSaved = { msg ->
                settingsSnapshot = settingsStore.getSnapshot()
                narrator.setVoiceSpeed(settingsSnapshot.voiceSpeed)
                hasApiKey = settingsStore.hasCustomOrBuildKey()
                dailyLimitReached = settingsStore.isDailyLimitReached()
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showNeedKeyDialog) {
        AlertDialog(
            onDismissRequest = { showNeedKeyDialog = false },
            containerColor = Color(0xFFFFF8EC),
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = stringResource(R.string.need_key_title),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A2105),
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.need_key_body),
                    color = Color(0xFF5D3A1A),
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNeedKeyDialog = false
                        openParentSettingsByVoice()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                ) {
                    Text(stringResource(R.string.btn_open_parent_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNeedKeyDialog = false }) {
                    Text(stringResource(R.string.btn_close))
                }
            },
        )
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            containerColor = Color(0xFFFFF8EC),
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = stringResource(R.string.cam_perm_title),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A2105),
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.cam_perm_body),
                    color = Color(0xFF5D3A1A),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        if (permissionPermanentlyDenied) {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            context.startActivity(intent)
                        } else {
                            camAndMicLauncher.launch(
                                arrayOf(
                                    Manifest.permission.RECORD_AUDIO,
                                    Manifest.permission.CAMERA,
                                ),
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                ) {
                    Text(
                        stringResource(
                            if (permissionPermanentlyDenied) R.string.btn_open_settings else R.string.btn_allow,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = Color(0xFFFFF8EC),
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFD97706),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.about_title),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A2105),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.about_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF5D3A1A),
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFEFCA),
                        border = BorderStroke(1.dp, Color(0xFFE7C16B)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.about_dev),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF4A2105),
                                fontSize = 14.sp,
                            )
                            Text(
                                text = stringResource(R.string.about_email),
                                color = Color(0xFF6B3A10),
                                fontSize = 13.sp,
                            )
                            Text(
                                text = stringResource(R.string.about_github),
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF6B3A10),
                                fontSize = 13.sp,
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                color = Color(0xFF8C5828),
                                fontSize = 12.sp,
                            )
                            Text(
                                text = if (RustCoreBridge.isNativeLoaded) {
                                    "Engine: ${RustCoreBridge.nativeEngineVersion()}"
                                } else {
                                    "Engine: Ramji Kotlin Fallback"
                                },
                                color = Color(0xFF8C5828),
                                fontSize = 12.sp,
                            )
                            Text(
                                text = "Earned Stars: ${settingsSnapshot.earnedStars}",
                                color = Color(0xFF6B3A10),
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAboutDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                ) {
                    Text(stringResource(R.string.btn_close))
                }
            },
        )
    }
}

private fun checkNetworkAvailable(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)
}

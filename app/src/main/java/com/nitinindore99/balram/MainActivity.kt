package com.nitinindore99.balram

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nitinindore99.balram.audio.LiveAudioPipeline
import com.nitinindore99.balram.audio.OfflineSpeechListener
import com.nitinindore99.balram.audio.OfflineVoiceCommand
import com.nitinindore99.balram.audio.VoiceCommandRouter
import com.nitinindore99.balram.gemini.GeminiLiveClient
import com.nitinindore99.balram.gemini.KidQuestion
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.gemini.RamjiQuestionEngine
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.renderer.Ram3dStageView
import com.nitinindore99.balram.stories.HindiStories
import com.nitinindore99.balram.stories.HindiStory
import com.nitinindore99.balram.stories.StoryArtCanvas
import com.nitinindore99.balram.stories.StoryNarrator
import com.nitinindore99.balram.ui.CameraPreviewBox
import com.nitinindore99.balram.ui.ParentSettingsDialog
import com.nitinindore99.balram.ui.StoriesScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ActiveScreen { HOME, STORIES }
private enum class LiveMode { NONE, VOICE, CAMERA }

private val RamjiColorScheme = lightColorScheme(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDF9B),
    onPrimaryContainer = Color(0xFF4A2105),
    secondary = Color(0xFFC2410C),
    onSecondary = Color.White,
    background = Color(0xFFFFF7E5),
    onBackground = Color(0xFF3E200B),
    surface = Color(0xFFFFFDF7),
    onSurface = Color(0xFF3E200B),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = RamjiColorScheme) {
                RamjiApp(activity = this)
            }
        }
    }
}

@Composable
private fun RamjiApp(activity: ComponentActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val settingsStore = remember { ParentSettingsStore(context) }
    val narrator = remember { StoryNarrator(context) }
    val geminiClient = remember { GeminiLiveClient(scope) }
    val offlineSpeech = remember { OfflineSpeechListener(context) }

    var activeScreen by remember { mutableStateOf(ActiveScreen.HOME) }
    var liveMode by remember { mutableStateOf(LiveMode.NONE) }

    // Main screen defaults to always-on live voice + front camera whenever permitted & key configured
    var autoLiveEnabled by remember { mutableStateOf(true) }
    var frontCameraActive by remember { mutableStateOf(true) }
    var resumeTick by remember { mutableIntStateOf(0) }

    var hasApiKey by remember { mutableStateOf(settingsStore.hasCustomOrBuildKey()) }
    var showParentSettings by remember { mutableStateOf(false) }
    var showNeedKeyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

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

    var storyStartId by remember { mutableStateOf<String?>(null) }
    var storyAutoPlay by remember { mutableStateOf(false) }
    var lastRandomStoryId by remember { mutableStateOf<String?>(null) }

    // Live story overlay on Home Screen so Gemini AI can narrate directly in rich natural voice
    var liveOverlayStory by remember { mutableStateOf<HindiStory?>(null) }
    var liveOverlayPage by remember { mutableIntStateOf(0) }

    var askedQuestionIds by remember { mutableStateOf(setOf<String>()) }
    var currentQuestion by remember { mutableStateOf<KidQuestion?>(null) }

    val liveState by geminiClient.state.collectAsState()
    val liveEnergy by geminiClient.voiceEnergy.collectAsState()
    val userTranscript by geminiClient.userTranscript.collectAsState()
    val ramTranscript by geminiClient.ramTranscript.collectAsState()
    val liveError by geminiClient.errorMessage.collectAsState()
    val lastActivityAtMs by geminiClient.lastActivityAtMs.collectAsState()

    val ttsSpeaking by narrator.isSpeaking.collectAsState()
    val ttsEnergy by narrator.cadenceEnergy.collectAsState()
    val offlineListening by offlineSpeech.isListening.collectAsState()

    val defaultGreeting = stringResource(R.string.greet_default)
    val crownGreeting = stringResource(R.string.greet_crown)
    val giggleGreeting = stringResource(R.string.greet_giggle)
    val bowGreeting = stringResource(R.string.greet_bow)

    var localSpeechBubble by remember { mutableStateOf(defaultGreeting) }
    var transientMood by remember { mutableStateOf<LordRamRenderer.Mood?>(null) }
    var offlineChimeEnergy by remember { mutableFloatStateOf(0f) }
    var reactionNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(reactionNonce) {
        if (reactionNonce > 0) {
            delay(2800L)
            transientMood = null
            offlineChimeEnergy = 0f
        }
    }

    fun triggerLocalPlay(
        mood: LordRamRenderer.Mood,
        message: String,
        playChime: Boolean = false,
        speakLine: Boolean = true,
    ) {
        transientMood = mood
        localSpeechBubble = message
        reactionNonce += 1
        if (playChime) {
            scope.launch {
                offlineChimeEnergy = 0.65f
                LiveAudioPipeline().playJoyfulChime()
                offlineChimeEnergy = 0f
            }
        }
        if (speakLine && liveMode == LiveMode.NONE) {
            narrator.speak(message)
        }
    }

    fun askNextPlayfulQuestion() {
        val nextQ = RamjiQuestionEngine.pickRandom(excludeIds = askedQuestionIds)
        val updatedSet = (askedQuestionIds + nextQ.id).let { set ->
            if (set.size >= RamjiQuestionEngine.questions.size) setOf(nextQ.id) else set
        }
        askedQuestionIds = updatedSet
        currentQuestion = nextQ

        if (nextQ.wantsCameraLook && camGranted) {
            frontCameraActive = true
        }

        if (liveMode != LiveMode.NONE &&
            (liveState == GeminiLiveClient.ConnectionState.LISTENING ||
                liveState == GeminiLiveClient.ConnectionState.SPEAKING)
        ) {
            geminiClient.sendTextPrompt(nextQ.geminiInstructionPrompt)
        } else {
            triggerLocalPlay(
                mood = LordRamRenderer.Mood.SPEAKING,
                message = nextQ.hindiText,
                playChime = true,
                speakLine = true,
            )
        }
    }

    fun startRandomKidStory(topicHint: String? = null) {
        val story = HindiStories.pickRandom(excludeId = lastRandomStoryId)
        lastRandomStoryId = story.id
        currentQuestion = null

        if (liveMode != LiveMode.NONE &&
            (liveState == GeminiLiveClient.ConnectionState.LISTENING ||
                liveState == GeminiLiveClient.ConnectionState.SPEAKING)
        ) {
            liveOverlayStory = story
            liveOverlayPage = 0
            val storyBody = story.pages.joinToString(" ") { it.hindiText }
            val prompt = buildString {
                append("अब बच्चों के लिए आज की प्यारी हिंदी में ये मज़ेदार कहानी सुनाओ: '${story.titleHindi}'. ")
                if (!topicHint.isNullOrBlank()) {
                    append("बच्चे की पसंद: $topicHint. ")
                }
                append("बिल्कुल जीवंत, मज़ेदार और प्यार भरी आवाज़ में सुनाओ और अंत में सीख बताओ: ${story.moralHindi}. ")
                append("कहानी: $storyBody")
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

    fun startOrRefreshLiveSession(customOpeningPrompt: String? = null) {
        val key = settingsStore.getGeminiApiKey()
        if (key.isBlank() || !micGranted) return
        narrator.stop()
        offlineSpeech.stopListening()
        transientMood = null

        val targetMode = if (camGranted && frontCameraActive) LiveMode.CAMERA else LiveMode.VOICE
        liveMode = targetMode

        val starterQ = RamjiQuestionEngine.pickRandom(excludeIds = askedQuestionIds)
        askedQuestionIds = askedQuestionIds + starterQ.id
        currentQuestion = starterQ

        val opening = customOpeningPrompt ?: if (targetMode == LiveMode.CAMERA) {
            "आज के समय की प्यारी हिंदी में बच्चे से कहो: 'अरे वाह बेटा, नमस्ते! मैं आपका दोस्त रामजी हूँ — आप कैमरे में बहुत प्यारे लग रहे हो! ${starterQ.hindiText}' फिर बच्चे का जवाब ध्यान से सुनो।"
        } else {
            "आज के समय की प्यारी हिंदी में बच्चे से कहो: 'अरे बेटा, नमस्ते! मैं आपका दोस्त रामजी हूँ! ${starterQ.hindiText}' फिर बच्चे का जवाब सुनो।"
        }
        geminiClient.connect(
            apiKey = key,
            voiceName = settingsStore.getSelectedVoice(),
            openingPrompt = opening,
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
            frontCameraActive = camGranted
            if (settingsStore.hasCustomOrBuildKey()) {
                startOrRefreshLiveSession()
            } else {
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

    // Handle Android lifecycle: always pause HW on STOP, auto-resume Main Screen Live on RESUME
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    micGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    camGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasApiKey = settingsStore.hasCustomOrBuildKey()
                    resumeTick += 1
                }
                Lifecycle.Event.ON_STOP -> {
                    geminiClient.disconnect()
                    liveMode = LiveMode.NONE
                    narrator.stop()
                    offlineSpeech.stopListening()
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
        }
    }

    // Automatic always-on Live Voice + Front Camera + Gemini whenever on Main Screen
    LaunchedEffect(
        activeScreen,
        autoLiveEnabled,
        showParentSettings,
        hasApiKey,
        micGranted,
        camGranted,
        resumeTick,
    ) {
        if (activeScreen == ActiveScreen.HOME &&
            autoLiveEnabled &&
            !showParentSettings &&
            hasApiKey &&
            micGranted
        ) {
            if (liveState == GeminiLiveClient.ConnectionState.DISCONNECTED) {
                startOrRefreshLiveSession()
            } else {
                liveMode = if (camGranted && frontCameraActive) LiveMode.CAMERA else LiveMode.VOICE
            }
        } else if (activeScreen != ActiveScreen.HOME || showParentSettings) {
            geminiClient.disconnect()
            liveMode = LiveMode.NONE
        }
    }

    // Synchronize front camera toggle seamlessly during live chat
    LaunchedEffect(frontCameraActive, camGranted, liveMode) {
        if (liveMode != LiveMode.NONE) {
            liveMode = if (camGranted && frontCameraActive) LiveMode.CAMERA else LiveMode.VOICE
        }
    }

    // Handle Gemini Live voice-driven tool calls for controlling app sections & features
    LaunchedEffect(geminiClient) {
        geminiClient.toolCallEvents.collect { call ->
            when (call.name) {
                "play_random_story" -> {
                    val topic = call.args["topic"]
                    startRandomKidStory(topic)
                    geminiClient.sendToolResponse(call.id, call.name, "Opened random kids story on screen.")
                }
                "next_story_page" -> {
                    val st = liveOverlayStory
                    if (st != null && liveOverlayPage < st.pages.lastIndex) {
                        liveOverlayPage += 1
                    }
                    geminiClient.sendToolResponse(call.id, call.name, "Moved story page forward.")
                }
                "close_story" -> {
                    liveOverlayStory = null
                    geminiClient.sendToolResponse(call.id, call.name, "Closed story view.")
                }
                "set_camera_mode" -> {
                    val enabled = call.args["enabled"] != "false"
                    if (enabled && !camGranted) {
                        showPermissionDialog = true
                        geminiClient.sendToolResponse(call.id, call.name, "Asking user for camera permission.")
                    } else {
                        frontCameraActive = enabled
                        geminiClient.sendToolResponse(call.id, call.name, "Camera enabled=$enabled")
                    }
                }
                "ask_random_question" -> {
                    askNextPlayfulQuestion()
                    geminiClient.sendToolResponse(call.id, call.name, "Prompted random kids question.")
                }
                "trigger_reaction" -> {
                    val kind = call.args["kind"] ?: "laugh"
                    val mood = when (kind.lowercase()) {
                        "blessing" -> LordRamRenderer.Mood.BLESSING
                        "smile" -> LordRamRenderer.Mood.IDLE
                        else -> LordRamRenderer.Mood.LAUGHING
                    }
                    transientMood = mood
                    reactionNonce += 1
                    if (mood == LordRamRenderer.Mood.LAUGHING || mood == LordRamRenderer.Mood.BLESSING) {
                        scope.launch {
                            offlineChimeEnergy = 0.65f
                            LiveAudioPipeline().playJoyfulChime()
                            offlineChimeEnergy = 0f
                        }
                    }
                    geminiClient.sendToolResponse(call.id, call.name, "Played 3D $kind animation.")
                }
                "open_parent_settings" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Opened Parent Settings.")
                    geminiClient.disconnect()
                    liveMode = LiveMode.NONE
                    showParentSettings = true
                }
                "pause_live_chat" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Pausing live session.")
                    pauseLiveSession()
                }
                else -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Done.")
                }
            }
        }
    }

    // Proactive Random Question timer when child & Ramji are quiet on Main Screen
    LaunchedEffect(activeScreen, liveState, lastActivityAtMs, liveOverlayStory, showParentSettings) {
        if (activeScreen == ActiveScreen.HOME &&
            liveMode != LiveMode.NONE &&
            liveState == GeminiLiveClient.ConnectionState.LISTENING &&
            liveOverlayStory == null &&
            !showParentSettings
        ) {
            delay(16_000L)
            val quietForMs = System.currentTimeMillis() - geminiClient.lastActivityAtMs.value
            if (quietForMs >= 15_000L &&
                liveMode != LiveMode.NONE &&
                geminiClient.state.value == GeminiLiveClient.ConnectionState.LISTENING &&
                liveOverlayStory == null
            ) {
                askNextPlayfulQuestion()
            }
        }
    }

    fun startOfflineVoiceCommand() {
        if (!micGranted) {
            showPermissionDialog = true
            return
        }
        narrator.stop()
        offlineSpeech.startListening(
            onResultText = { spoken ->
                when (VoiceCommandRouter.classifyOfflineHindiCommand(spoken)) {
                    OfflineVoiceCommand.PLAY_RANDOM_STORY -> startRandomKidStory()
                    OfflineVoiceCommand.LAUGH -> triggerLocalPlay(
                        mood = LordRamRenderer.Mood.LAUGHING,
                        message = "हाहाहा! $giggleGreeting",
                        playChime = true,
                    )
                    OfflineVoiceCommand.BLESSING -> triggerLocalPlay(
                        mood = LordRamRenderer.Mood.BLESSING,
                        message = crownGreeting,
                        playChime = true,
                    )
                    OfflineVoiceCommand.ASK_QUESTION -> askNextPlayfulQuestion()
                    OfflineVoiceCommand.ENABLE_CAMERA -> {
                        autoLiveEnabled = true
                        frontCameraActive = true
                        if (!camGranted) {
                            showPermissionDialog = true
                        } else if (!hasApiKey) {
                            showNeedKeyDialog = true
                        } else {
                            startOrRefreshLiveSession()
                        }
                    }
                    OfflineVoiceCommand.OPEN_STORIES -> {
                        storyStartId = null
                        storyAutoPlay = false
                        activeScreen = ActiveScreen.STORIES
                    }
                    OfflineVoiceCommand.OPEN_SETTINGS -> showParentSettings = true
                    OfflineVoiceCommand.UNKNOWN_CHAT -> triggerLocalPlay(
                        mood = LordRamRenderer.Mood.SPEAKING,
                        message = "अरे वाह बेटा! आपने कहा: “$spoken” — बहुत बढ़िया! अब बताओ, कहानी सुननी है या और खेलना है?",
                        playChime = true,
                    )
                }
            },
            onErrorMsg = {
                triggerLocalPlay(
                    mood = LordRamRenderer.Mood.LISTENING,
                    message = "अरे बेटा, फिर से प्यार से बोलो ना! बोलो “कहानी सुनाओ” या “नया सवाल”!",
                )
            },
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF7E5))
            .safeDrawingPadding(),
        color = Color.Transparent,
    ) {
        when (activeScreen) {
            ActiveScreen.STORIES -> {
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
                        if (hasApiKey && micGranted) {
                            autoLiveEnabled = true
                            startOrRefreshLiveSession(
                                customOpeningPrompt = "हमने अभी '${story.titleHindi}' कहानी पढ़ी (${story.moralHindi})। आज के समय की प्यारी हिंदी में बच्चे से पूछो कि उन्हें कहानी में क्या सबसे मज़ेदार लगा!",
                            )
                        } else {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.BLESSING,
                                message = "वाह! '${story.titleHindi}' मज़ेदार थी ना बेटा? सीख: ${story.moralHindi}",
                                playChime = true,
                            )
                        }
                    },
                )
            }

            ActiveScreen.HOME -> {
                val effectiveMood = when {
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
                    liveMode != LiveMode.NONE -> liveEnergy
                    ttsSpeaking -> ttsEnergy
                    else -> offlineChimeEnergy
                }

                HomeStageScreen(
                    liveMode = liveMode,
                    liveState = liveState,
                    liveError = liveError,
                    hasApiKey = hasApiKey,
                    micGranted = micGranted,
                    camGranted = camGranted,
                    frontCameraActive = frontCameraActive,
                    offlineListening = offlineListening,
                    userTranscript = userTranscript,
                    ramTranscript = ramTranscript,
                    localSpeechBubble = localSpeechBubble,
                    currentQuestion = currentQuestion,
                    liveOverlayStory = liveOverlayStory,
                    liveOverlayPage = liveOverlayPage,
                    effectiveMood = effectiveMood,
                    effectiveEnergy = effectiveEnergy,
                    onRequestPermissions = {
                        camAndMicLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.CAMERA,
                            ),
                        )
                    },
                    onOpenParentSettings = {
                        geminiClient.disconnect()
                        liveMode = LiveMode.NONE
                        showParentSettings = true
                    },
                    onOpenAbout = { showAboutDialog = true },
                    onToggleCameraPreview = {
                        if (!camGranted) {
                            showPermissionDialog = true
                        } else {
                            frontCameraActive = !frontCameraActive
                        }
                    },
                    onResumeLive = {
                        if (!micGranted) {
                            showPermissionDialog = true
                        } else if (!hasApiKey) {
                            showNeedKeyDialog = true
                        } else {
                            autoLiveEnabled = true
                            startOrRefreshLiveSession()
                        }
                    },
                    onPauseLive = { pauseLiveSession() },
                    onRandomStory = { startRandomKidStory() },
                    onOpenAllStories = {
                        geminiClient.disconnect()
                        liveMode = LiveMode.NONE
                        narrator.stop()
                        storyStartId = null
                        storyAutoPlay = false
                        activeScreen = ActiveScreen.STORIES
                    },
                    onOverlayPageChange = { newIdx ->
                        val st = liveOverlayStory
                        if (st != null) {
                            liveOverlayPage = newIdx.coerceIn(0, st.pages.lastIndex)
                        }
                    },
                    onOverlayClose = { liveOverlayStory = null },
                    onCameraFrame = { jpeg -> geminiClient.sendCameraFrame(jpeg) },
                    onTapZone = { zone ->
                        if (liveMode != LiveMode.NONE) {
                            val prompt = when (zone) {
                                LordRamRenderer.TouchZone.CROWN ->
                                    "बच्चे ने प्यार से आपके 3D मुकुट पर टैप किया! आज की प्यारी हिंदी में मुस्कुराकर छोटा सा आशीर्वाद दो।"
                                LordRamRenderer.TouchZone.FACE ->
                                    "बच्चे ने आपके गाल पर प्यारी गुदगुदी की! जोर से खिलखिलाकर हँसो और कोई मज़ेदार बात बोलो।"
                                LordRamRenderer.TouchZone.BOW_HAND ->
                                    "बच्चे ने आपके धनुष पर टैप किया! हिम्मत और अच्छा दोस्त बनने की एक प्यारी बात कहो।"
                                LordRamRenderer.TouchZone.HEART ->
                                    "बच्चे ने आपको हाय किया! पूछो आज उन्होंने क्या मज़े किए!"
                            }
                            geminiClient.sendTextPrompt(prompt)
                        } else {
                            when (zone) {
                                LordRamRenderer.TouchZone.CROWN -> triggerLocalPlay(
                                    mood = LordRamRenderer.Mood.BLESSING,
                                    message = crownGreeting,
                                    playChime = true,
                                )
                                LordRamRenderer.TouchZone.FACE -> triggerLocalPlay(
                                    mood = LordRamRenderer.Mood.LAUGHING,
                                    message = giggleGreeting,
                                    playChime = true,
                                )
                                LordRamRenderer.TouchZone.BOW_HAND -> triggerLocalPlay(
                                    mood = LordRamRenderer.Mood.BLESSING,
                                    message = bowGreeting,
                                )
                                LordRamRenderer.TouchZone.HEART -> triggerLocalPlay(
                                    mood = LordRamRenderer.Mood.SPEAKING,
                                    message = defaultGreeting,
                                )
                            }
                        }
                    },
                    onQuickLaugh = {
                        if (liveMode != LiveMode.NONE) {
                            geminiClient.sendTextPrompt(
                                "बच्चे के साथ खूब खिलखिलाकर हँसो और आज की हिंदी में कोई छोटा मज़ेदार चुटकुला या पहेली सुनाओ!",
                            )
                        } else {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.LAUGHING,
                                message = "हाहाहा! $giggleGreeting",
                                playChime = true,
                            )
                        }
                    },
                    onQuickBlessing = {
                        if (liveMode != LiveMode.NONE) {
                            geminiClient.sendTextPrompt(
                                "बच्चे को बहुत प्यारा आशीर्वाद दो ताकि वो खुश, बहादुर और स्मार्ट बने!",
                            )
                        } else {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.BLESSING,
                                message = crownGreeting,
                                playChime = true,
                            )
                        }
                    },
                    onQuickAskQuestion = { askNextPlayfulQuestion() },
                    onQuickReplyTap = { reply ->
                        if (liveMode != LiveMode.NONE) {
                            geminiClient.sendTextPrompt("बच्चे ने जवाब दिया: '$reply'. प्यार से तारीफ़ करके आगे बात करो!")
                        } else {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.LAUGHING,
                                message = "अरे वाह बेटा! “$reply” सुनकर बहुत अच्छा लगा! शाबाश!",
                                playChime = true,
                            )
                        }
                    },
                    onOfflineVoiceCommand = { startOfflineVoiceCommand() },
                )
            }
        }
    }

    if (showParentSettings) {
        ParentSettingsDialog(
            store = settingsStore,
            onDismiss = {
                showParentSettings = false
                resumeTick += 1
            },
            onSaved = { msg ->
                hasApiKey = settingsStore.hasCustomOrBuildKey()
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
                        showParentSettings = true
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeStageScreen(
    liveMode: LiveMode,
    liveState: GeminiLiveClient.ConnectionState,
    liveError: String?,
    hasApiKey: Boolean,
    micGranted: Boolean,
    camGranted: Boolean,
    frontCameraActive: Boolean,
    offlineListening: Boolean,
    userTranscript: String,
    ramTranscript: String,
    localSpeechBubble: String,
    currentQuestion: KidQuestion?,
    liveOverlayStory: HindiStory?,
    liveOverlayPage: Int,
    effectiveMood: LordRamRenderer.Mood,
    effectiveEnergy: Float,
    onRequestPermissions: () -> Unit,
    onOpenParentSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onToggleCameraPreview: () -> Unit,
    onResumeLive: () -> Unit,
    onPauseLive: () -> Unit,
    onRandomStory: () -> Unit,
    onOpenAllStories: () -> Unit,
    onOverlayPageChange: (Int) -> Unit,
    onOverlayClose: () -> Unit,
    onCameraFrame: (ByteArray) -> Unit,
    onTapZone: (LordRamRenderer.TouchZone) -> Unit,
    onQuickLaugh: () -> Unit,
    onQuickBlessing: () -> Unit,
    onQuickAskQuestion: () -> Unit,
    onQuickReplyTap: (String) -> Unit,
    onOfflineVoiceCommand: () -> Unit,
) {
    val ramjiCd = stringResource(R.string.cd_bal_ram)

    val statusText = when {
        !micGranted -> stringResource(R.string.status_need_perms)
        liveMode != LiveMode.NONE -> when (liveState) {
            GeminiLiveClient.ConnectionState.CONNECTING -> stringResource(R.string.status_connecting)
            GeminiLiveClient.ConnectionState.LISTENING -> if (liveMode == LiveMode.CAMERA) {
                stringResource(R.string.status_camera_live)
            } else {
                stringResource(R.string.status_listening)
            }
            GeminiLiveClient.ConnectionState.SPEAKING -> stringResource(R.string.status_speaking)
            GeminiLiveClient.ConnectionState.ERROR -> liveError ?: stringResource(R.string.status_ready)
            GeminiLiveClient.ConnectionState.DISCONNECTED -> stringResource(R.string.status_ready)
        }
        offlineListening -> "बोलो बेटा, मैं सुन रहा हूँ…"
        hasApiKey -> stringResource(R.string.status_ready)
        else -> stringResource(R.string.status_offline_fun)
    }

    val statusChipBg = when {
        liveState == GeminiLiveClient.ConnectionState.ERROR -> Color(0xFFFFD6D6)
        liveState == GeminiLiveClient.ConnectionState.SPEAKING -> Color(0xFFFFD97D)
        liveMode != LiveMode.NONE || offlineListening -> Color(0xFFD9F9D9)
        else -> Color(0xFFFFEECC)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFF8E8),
                        Color(0xFFFFEAC0),
                        Color(0xFFFCD998),
                    ),
                ),
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Royal Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFFFD54F),
                border = BorderStroke(1.5.dp, Color(0xFFC2410C)),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "ॐ",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF881D06),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4A2105),
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF8A4B16),
                )
            }

            // Camera quick toggle when Live is active
            if (liveMode != LiveMode.NONE) {
                IconButton(
                    onClick = onToggleCameraPreview,
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (frontCameraActive && camGranted) Color(0xFFFFD54F) else Color(0xFFFFFDF7),
                            CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = if (frontCameraActive && camGranted) {
                            Icons.Rounded.Videocam
                        } else {
                            Icons.Rounded.VideocamOff
                        },
                        contentDescription = stringResource(R.string.mode_camera),
                        tint = Color(0xFF5D2906),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            IconButton(
                onClick = onOpenParentSettings,
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFFFFFDF7), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = Color(0xFF6B3A10),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onOpenAbout,
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFFFFFDF7), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.cd_about),
                    tint = Color(0xFF6B3A10),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live Status Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = statusChipBg,
            border = BorderStroke(1.dp, Color(0xFFE6BD6B)),
        ) {
            Text(
                text = statusText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF4A2105),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live Story Card Overlay when Gemini Live narrates a random kids story!
        if (liveOverlayStory != null) {
            val page = liveOverlayStory.pages[liveOverlayPage.coerceIn(0, liveOverlayStory.pages.lastIndex)]
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7)),
                border = BorderStroke(1.5.dp, Color(0xFFE4AE42)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StoryArtCanvas(
                            scene = page.scene,
                            topColor = page.bgTopColor,
                            bottomColor = page.bgBottomColor,
                            accentColor = page.accentColor,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = liveOverlayStory.titleHindi,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A2105),
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = page.hindiText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Color(0xFF5D3A1A),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onOverlayClose, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.btn_close),
                                tint = Color(0xFF7D481B),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onOverlayPageChange(liveOverlayPage - 1) },
                            enabled = liveOverlayPage > 0,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = stringResource(R.string.story_page_indicator, liveOverlayPage + 1, liveOverlayStory.pages.size),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6B3A10),
                        )
                        OutlinedButton(
                            onClick = { onOverlayPageChange(liveOverlayPage + 1) },
                            enabled = liveOverlayPage < liveOverlayStory.pages.lastIndex,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        FilledTonalButton(
                            onClick = onRandomStory,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFFE09A)),
                        ) {
                            Icon(Icons.Rounded.Casino, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.btn_random_story), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Speech Bubble + Offline Suggested Replies for Interactive Questions
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7)),
                border = BorderStroke(1.5.dp, Color(0xFFE8C374)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (liveMode != LiveMode.NONE && userTranscript.isNotBlank()) {
                        Text(
                            text = "आप: $userTranscript",
                            fontSize = 12.sp,
                            color = Color(0xFF9A5B22),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val bubbleMessage = when {
                        liveMode != LiveMode.NONE && ramTranscript.isNotBlank() -> ramTranscript
                        liveMode != LiveMode.NONE -> statusText
                        else -> localSpeechBubble
                    }
                    Text(
                        text = bubbleMessage,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF3E200B),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (currentQuestion != null && liveMode == LiveMode.NONE && currentQuestion.quickRepliesHindi.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            currentQuestion.quickRepliesHindi.forEach { reply ->
                                SuggestionChip(
                                    onClick = { onQuickReplyTap(reply) },
                                    label = { Text(reply, fontSize = 11.sp) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = Color(0xFFFFF1CC),
                                        labelColor = Color(0xFF5D2906),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Interactive 3D Ramji Stage + Floating Front Camera PiP + 1-tap Permission Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Ram3dStageView(
                mood = effectiveMood,
                voiceEnergy = effectiveEnergy,
                onTapZone = onTapZone,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = ramjiCd },
            )

            // Front Camera Floating PiP (Always Active in Live Camera Mode on Main Screen)
            androidx.compose.animation.AnimatedVisibility(
                visible = liveMode == LiveMode.CAMERA && camGranted,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 4.dp),
            ) {
                Card(
                    modifier = Modifier.size(width = 104.dp, height = 138.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.5.dp, Color(0xFFFFC107)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                ) {
                    CameraPreviewBox(
                        onFrameJpeg = onCameraFrame,
                        initialLensFacing = CameraSelector.LENS_FACING_FRONT,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Friendly one-tap prompt on first launch when Mic / Camera permission is needed
            if (!micGranted) {
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFDF9B).copy(alpha = 0.96f)),
                    border = BorderStroke(1.5.dp, Color(0xFFD97706)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "रामजी से लाइव बोलने और दिखने के लिए अनुमति दें",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF4A2105),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onRequestPermissions,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        ) {
                            Text(stringResource(R.string.btn_allow), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Playful Talking-Ram Quick Reaction Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickReactionPill(
                label = stringResource(R.string.btn_laugh_with_ram),
                icon = Icons.Rounded.SentimentVerySatisfied,
                onClick = onQuickLaugh,
                modifier = Modifier.weight(1f),
            )
            QuickReactionPill(
                label = stringResource(R.string.btn_blessing),
                icon = Icons.Rounded.Favorite,
                onClick = onQuickBlessing,
                modifier = Modifier.weight(1f),
            )
            QuickReactionPill(
                label = stringResource(R.string.btn_ask_question),
                icon = Icons.Rounded.QuestionAnswer,
                onClick = onQuickAskQuestion,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Primary Kid-Friendly Controls Dock ("Kahani Sunao" Random + All Stories + Live/Voice)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryModeCard(
                title = stringResource(R.string.mode_stories),
                icon = Icons.Rounded.Casino,
                bgColor = Color(0xFFD97706),
                contentColor = Color.White,
                onClick = onRandomStory,
                modifier = Modifier.weight(1.15f),
            )
            PrimaryModeCard(
                title = stringResource(R.string.btn_story_library),
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                bgColor = Color(0xFFFFFDF7),
                contentColor = Color(0xFF5D2906),
                borderColor = Color(0xFFE1AA44),
                onClick = onOpenAllStories,
                modifier = Modifier.weight(1f),
            )

            if (liveMode != LiveMode.NONE) {
                PrimaryModeCard(
                    title = stringResource(R.string.btn_stop_live),
                    icon = Icons.Rounded.Stop,
                    bgColor = Color(0xFFC62828),
                    contentColor = Color.White,
                    onClick = onPauseLive,
                    modifier = Modifier.weight(0.95f),
                )
            } else {
                PrimaryModeCard(
                    title = if (hasApiKey && micGranted) {
                        stringResource(R.string.btn_resume_live)
                    } else {
                        stringResource(R.string.btn_offline_voice)
                    },
                    icon = if (offlineListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    bgColor = Color(0xFFB45309),
                    contentColor = Color.White,
                    onClick = {
                        if (hasApiKey) onResumeLive() else onOfflineVoiceCommand()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuickReactionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = Color(0xFFFFFBF0),
            contentColor = Color(0xFF5D2906),
        ),
        border = BorderStroke(1.dp, Color(0xFFE7BD64)),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFD97706),
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PrimaryModeCard(
    title: String,
    icon: ImageVector,
    bgColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Transparent,
) {
    Card(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = if (borderColor != Color.Transparent) BorderStroke(1.5.dp, borderColor) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(23.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

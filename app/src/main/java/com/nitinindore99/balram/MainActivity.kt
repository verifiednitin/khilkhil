package com.nitinindore99.balram

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.gemini.RamjiQuestionEngine
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.renderer.RamjiIdolStage
import com.nitinindore99.balram.stories.HindiStories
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
    background = Color(0xFF9E691F),
    onBackground = Color(0xFF3E200B),
    surface = Color(0xFFFFFDF7),
    onSurface = Color(0xFF3E200B),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            MaterialTheme(colorScheme = RamjiColorScheme) {
                RamjiApp(activity = this)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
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

    var autoLiveEnabled by remember { mutableStateOf(true) }
    var frontCameraActive by remember { mutableStateOf(true) }
    var resumeTick by remember { mutableIntStateOf(0) }

    var hasApiKey by remember { mutableStateOf(settingsStore.hasCustomOrBuildKey()) }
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

    var askedQuestionIds by remember { mutableStateOf(setOf<String>()) }
    var lastToolHandledAtMs by remember { mutableLongStateOf(0L) }
    var lastHandledTranscript by remember { mutableStateOf("") }

    val liveState by geminiClient.state.collectAsState()
    val liveEnergy by geminiClient.voiceEnergy.collectAsState()
    val userTranscript by geminiClient.userTranscript.collectAsState()
    val lastActivityAtMs by geminiClient.lastActivityAtMs.collectAsState()

    val ttsSpeaking by narrator.isSpeaking.collectAsState()
    val ttsEnergy by narrator.cadenceEnergy.collectAsState()
    val offlineListening by offlineSpeech.isListening.collectAsState()

    val defaultGreeting = stringResource(R.string.greet_default)
    val crownGreeting = stringResource(R.string.greet_crown)
    val giggleGreeting = stringResource(R.string.greet_giggle)
    val bowGreeting = stringResource(R.string.greet_bow)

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
        if (liveMode != LiveMode.NONE &&
            (liveState == GeminiLiveClient.ConnectionState.LISTENING ||
                liveState == GeminiLiveClient.ConnectionState.SPEAKING)
        ) {
            // Narrate directly on Main Screen in rich expressive Gemini AI voice (zero cards/captions!)
            val storyBody = story.pages.joinToString(" ") { it.hindiText }
            val prompt = buildString {
                append("अब बच्चे को बिना किसी स्क्रीन कार्ड के सीधे अपनी मज़ेदार, जीवंत आवाज़ में आज की प्यारी हिंदी में यह कहानी सुनाओ: '${story.titleHindi}'. ")
                if (!topicHint.isNullOrBlank()) {
                    append("बच्चे की पसंद: $topicHint. ")
                }
                append("कहानी पूरी और बहुत प्यारे अंदाज़ में सुनाओ, और अंत में एक लाइन में इसकी सीख बताओ: ${story.moralHindi}. ")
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

    fun openStoriesLibraryByVoice() {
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
        showAboutDialog = false
        geminiClient.disconnect()
        liveMode = LiveMode.NONE
        showParentSettings = true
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

        val opening = customOpeningPrompt ?: if (targetMode == LiveMode.CAMERA) {
            "आज के समय की प्यारी हिंदी में बच्चे से कहो: 'अरे वाह बेटा, नमस्ते! मैं आपका दोस्त रामजी हूँ — कैमरे में आप बड़े क्यूट लग रहे हो! ${starterQ.hindiText}' फिर बच्चे का जवाब ध्यान से सुनो।"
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
            } else if (!promptedMissingKeyOnce) {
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

    // Automatically request runtime Mic + Front Camera permissions on initial arrival if missing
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

    // Android lifecycle hygiene: stop hardware in background, auto-resume Main Screen Live on return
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

    // Automatic Always-On Voice + Front Camera + Gemini whenever on Main Screen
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

    // Sync camera toggle during live session
    LaunchedEffect(frontCameraActive, camGranted, liveMode) {
        if (liveMode != LiveMode.NONE) {
            liveMode = if (camGranted && frontCameraActive) LiveMode.CAMERA else LiveMode.VOICE
        }
    }

    // Handle Gemini Live voice-driven tool calls for every tab, modal, story, and reaction
    LaunchedEffect(geminiClient) {
        geminiClient.toolCallEvents.collect { call ->
            lastToolHandledAtMs = System.currentTimeMillis()
            when (call.name) {
                "play_random_story" -> {
                    val topic = call.args["topic"]
                    startRandomKidStory(topic)
                    geminiClient.sendToolResponse(call.id, call.name, "Started narrating random kids story.")
                }
                "open_stories_library" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Opening stories screen.")
                    openStoriesLibraryByVoice()
                }
                "next_story_page", "close_story" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Acknowledged.")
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
                    geminiClient.sendToolResponse(call.id, call.name, "Played $kind animation.")
                }
                "open_parent_settings" -> {
                    geminiClient.sendToolResponse(call.id, call.name, "Opened Parent Settings.")
                    openParentSettingsByVoice()
                }
                "open_about" -> {
                    openAboutByVoice()
                    geminiClient.sendToolResponse(call.id, call.name, "Opened About dialog with Nithin Rajput, nitinindore99 details.")
                }
                "close_active_modal" -> {
                    showAboutDialog = false
                    showParentSettings = false
                    showNeedKeyDialog = false
                    geminiClient.sendToolResponse(call.id, call.name, "Closed active dialog.")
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

    // Transcript safety-net voice command backup when speaking Settings / About / Stories directly
    LaunchedEffect(userTranscript) {
        val text = userTranscript.trim()
        if (text.isBlank() || text == lastHandledTranscript) return@LaunchedEffect
        lastHandledTranscript = text
        if (System.currentTimeMillis() - lastToolHandledAtMs < 2500L) return@LaunchedEffect

        when (VoiceCommandRouter.classifyOfflineHindiCommand(text)) {
            OfflineVoiceCommand.OPEN_ABOUT -> openAboutByVoice()
            OfflineVoiceCommand.OPEN_SETTINGS -> openParentSettingsByVoice()
            OfflineVoiceCommand.OPEN_STORIES -> openStoriesLibraryByVoice()
            OfflineVoiceCommand.CLOSE_PANEL -> {
                showAboutDialog = false
                showParentSettings = false
                showNeedKeyDialog = false
            }
            else -> Unit
        }
    }

    // Offline hands-free continuous Hindi SpeechRecognizer loop when no Gemini Key / Live is paused
    LaunchedEffect(
        activeScreen,
        liveMode,
        micGranted,
        showParentSettings,
        showAboutDialog,
        showPermissionDialog,
        showNeedKeyDialog,
        ttsSpeaking,
    ) {
        if (activeScreen == ActiveScreen.HOME &&
            liveMode == LiveMode.NONE &&
            micGranted &&
            !showParentSettings &&
            !showAboutDialog &&
            !showPermissionDialog &&
            !showNeedKeyDialog &&
            !ttsSpeaking &&
            offlineSpeech.isAvailable
        ) {
            delay(900L)
            offlineSpeech.startListening(
                onResultText = { spoken ->
                    when (VoiceCommandRouter.classifyOfflineHindiCommand(spoken)) {
                        OfflineVoiceCommand.OPEN_ABOUT -> openAboutByVoice()
                        OfflineVoiceCommand.OPEN_SETTINGS -> openParentSettingsByVoice()
                        OfflineVoiceCommand.CLOSE_PANEL -> {
                            showAboutDialog = false
                            showParentSettings = false
                        }
                        OfflineVoiceCommand.PLAY_RANDOM_STORY -> startRandomKidStory()
                        OfflineVoiceCommand.OPEN_STORIES -> openStoriesLibraryByVoice()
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
                        OfflineVoiceCommand.UNKNOWN_CHAT -> triggerLocalPlay(
                            mood = LordRamRenderer.Mood.SPEAKING,
                            message = "अरे वाह बेटा! आपने कहा: “$spoken” — बहुत मज़ेदार! बोलो “कहानी सुनाओ” या “नया सवाल”!",
                            playChime = true,
                        )
                    }
                },
            )
        } else {
            offlineSpeech.stopListening()
        }
    }

    // Prompt once on launch if Mic is granted but Gemini API key isn't set yet
    LaunchedEffect(activeScreen, micGranted, hasApiKey) {
        if (activeScreen == ActiveScreen.HOME && micGranted && !hasApiKey && !promptedMissingKeyOnce) {
            promptedMissingKeyOnce = true
            showNeedKeyDialog = true
        }
    }

    // Proactive Random Question timer during quiet moments on Main Screen
    LaunchedEffect(activeScreen, liveState, lastActivityAtMs, showParentSettings, showAboutDialog) {
        if (activeScreen == ActiveScreen.HOME &&
            liveMode != LiveMode.NONE &&
            liveState == GeminiLiveClient.ConnectionState.LISTENING &&
            !showParentSettings &&
            !showAboutDialog
        ) {
            delay(16_000L)
            val quietForMs = System.currentTimeMillis() - geminiClient.lastActivityAtMs.value
            if (quietForMs >= 15_000L &&
                liveMode != LiveMode.NONE &&
                geminiClient.state.value == GeminiLiveClient.ConnectionState.LISTENING
            ) {
                askNextPlayfulQuestion()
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

            val ramjiCd = stringResource(R.string.cd_bal_ram)

            // Pure Button-Free, Caption-Free Full-Screen 3D Ramji + Front Camera PiP ONLY
            Box(modifier = Modifier.fillMaxSize()) {
                RamjiIdolStage(
                    mood = effectiveMood,
                    voiceEnergy = effectiveEnergy,
                    onTapZone = { zone ->
                        if (liveMode == LiveMode.NONE && hasApiKey && micGranted && !autoLiveEnabled) {
                            autoLiveEnabled = true
                            startOrRefreshLiveSession()
                        } else if (liveMode != LiveMode.NONE) {
                            val prompt = when (zone) {
                                LordRamRenderer.TouchZone.CROWN ->
                                    "बच्चे ने प्यार से आपके बाल मुकुट पर टैप किया! आज की प्यारी हिंदी में मुस्कुराकर छोटा सा आशीर्वाद दो।"
                                LordRamRenderer.TouchZone.FACE ->
                                    "बच्चे ने आपके गाल पर प्यारी गुदगुदी की! जोर से खिलखिलाकर हँसो और कोई मज़ेदार बात बोलो।"
                                LordRamRenderer.TouchZone.BOW_HAND ->
                                    "बच्चे ने आपके धनुष पर टैप किया! हिम्मत और अच्छा दोस्त बनने की एक प्यारी बात कहो।"
                                LordRamRenderer.TouchZone.HEART ->
                                    "बच्चे ने आपको प्यार से टैप किया! उनसे उनकी पसंद की मज़ेदार बात पूछो।"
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
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = ramjiCd },
                )

                // Discreet invisible emergency long-press corner for silent rooms (zero visible button)
                Box(
                    modifier = Modifier
                        .safeDrawingPadding()
                        .align(Alignment.TopStart)
                        .size(72.dp)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                            onLongClick = { openParentSettingsByVoice() },
                        ),
                )

                // Floating Front Camera PiP (pure preview, zero buttons, zero captions)
                androidx.compose.animation.AnimatedVisibility(
                    visible = liveMode == LiveMode.CAMERA && camGranted,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .safeDrawingPadding()
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp),
                ) {
                    Card(
                        modifier = Modifier.size(width = 88.dp, height = 118.dp),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.dp, Color(0xFFFFD54F)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    ) {
                        CameraPreviewBox(
                            onFrameJpeg = { jpeg -> geminiClient.sendCameraFrame(jpeg) },
                            initialLensFacing = CameraSelector.LENS_FACING_FRONT,
                            showSwitchButton = false,
                            modifier = Modifier.fillMaxSize(),
                        )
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

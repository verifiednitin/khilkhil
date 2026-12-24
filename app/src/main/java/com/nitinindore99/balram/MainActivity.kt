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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import com.nitinindore99.balram.gemini.GeminiLiveClient
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.stories.HindiStory
import com.nitinindore99.balram.stories.StoryNarrator
import com.nitinindore99.balram.ui.CameraPreviewBox
import com.nitinindore99.balram.ui.ParentSettingsDialog
import com.nitinindore99.balram.ui.StoriesScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ActiveScreen { HOME, STORIES }
private enum class LiveMode { NONE, VOICE, CAMERA }
private enum class PendingPermissionTarget { NONE, VOICE, CAMERA }

private val BalRamColorScheme = lightColorScheme(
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
            MaterialTheme(colorScheme = BalRamColorScheme) {
                BalRamApp(activity = this)
            }
        }
    }
}

@Composable
private fun BalRamApp(activity: ComponentActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val settingsStore = remember { ParentSettingsStore(context) }
    val narrator = remember { StoryNarrator(context) }
    val geminiClient = remember { GeminiLiveClient(scope) }

    var activeScreen by remember { mutableStateOf(ActiveScreen.HOME) }
    var liveMode by remember { mutableStateOf(LiveMode.NONE) }
    var hasApiKey by remember { mutableStateOf(settingsStore.hasCustomOrBuildKey()) }

    var showParentSettings by remember { mutableStateOf(false) }
    var showNeedKeyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var pendingPermissionTarget by remember { mutableStateOf(PendingPermissionTarget.NONE) }
    var showRationaleDialogFor by remember { mutableStateOf(PendingPermissionTarget.NONE) }
    var permissionPermanentlyDenied by remember { mutableStateOf(false) }

    var pendingStoryContext by remember { mutableStateOf<String?>(null) }
    var pendingStoryOpening by remember { mutableStateOf<String?>(null) }

    val liveState by geminiClient.state.collectAsState()
    val liveEnergy by geminiClient.voiceEnergy.collectAsState()
    val userTranscript by geminiClient.userTranscript.collectAsState()
    val ramTranscript by geminiClient.ramTranscript.collectAsState()
    val liveError by geminiClient.errorMessage.collectAsState()

    val ttsSpeaking by narrator.isSpeaking.collectAsState()
    val ttsEnergy by narrator.cadenceEnergy.collectAsState()

    val defaultGreeting = stringResource(R.string.greet_default)
    val crownGreeting = stringResource(R.string.greet_crown)
    val giggleGreeting = stringResource(R.string.greet_giggle)
    val bowGreeting = stringResource(R.string.greet_bow)

    var localSpeechBubble by remember { mutableStateOf(defaultGreeting) }
    var offlineMood by remember { mutableStateOf<LordRamRenderer.Mood?>(null) }
    var offlineChimeEnergy by remember { mutableFloatStateOf(0f) }
    var reactionNonce by remember { mutableIntStateOf(0) }

    // 60 FPS frame ticker driving Bal Ram breathing, blinking, sparkles, and lip-sync
    var frameTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { ms -> frameTimeMs = ms }
        }
    }

    // Auto-clear transient touch mood reactions back to gentle idle smile
    LaunchedEffect(reactionNonce) {
        if (reactionNonce > 0) {
            delay(2600L)
            offlineMood = null
            offlineChimeEnergy = 0f
        }
    }

    // Clean up Gemini Live & TTS resources when app backgrounds or activity destroys
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                geminiClient.disconnect()
                liveMode = LiveMode.NONE
                narrator.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            geminiClient.disconnect()
            narrator.release()
        }
    }

    fun startLiveSession(targetMode: LiveMode) {
        val key = settingsStore.getGeminiApiKey()
        if (key.isBlank()) {
            pendingStoryContext = null
            pendingStoryOpening = null
            showNeedKeyDialog = true
            return
        }
        narrator.stop()
        offlineMood = null
        liveMode = targetMode
        val contextStr = pendingStoryContext
        val opening = pendingStoryOpening ?: if (targetMode == LiveMode.CAMERA) {
            "Namaste pyare bachche! Camera chalu hai—dikhao aaj aap Ram ji ko kya dikhana chahte ho!"
        } else {
            "Jai Shri Ram pyare dost! Bolo, aaj hum kaun si baat karein ya kaun si kahani sunein?"
        }
        pendingStoryContext = null
        pendingStoryOpening = null
        geminiClient.connect(
            apiKey = key,
            voiceName = settingsStore.getSelectedVoice(),
            extraContext = contextStr,
            openingPrompt = opening,
        )
    }

    fun stopLiveSession() {
        geminiClient.disconnect()
        liveMode = LiveMode.NONE
    }

    val singleMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionPermanentlyDenied = false
            startLiveSession(LiveMode.VOICE)
        } else {
            permissionPermanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.RECORD_AUDIO,
            )
            pendingPermissionTarget = PendingPermissionTarget.VOICE
            showRationaleDialogFor = PendingPermissionTarget.VOICE
        }
    }

    val camAndMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val micOk = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val camOk = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (micOk && camOk) {
            permissionPermanentlyDenied = false
            startLiveSession(LiveMode.CAMERA)
        } else {
            val permanentlyBlocked = (!micOk && !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.RECORD_AUDIO,
            )) || (!camOk && !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
            ))
            permissionPermanentlyDenied = permanentlyBlocked
            pendingPermissionTarget = PendingPermissionTarget.CAMERA
            showRationaleDialogFor = PendingPermissionTarget.CAMERA
        }
    }

    fun requestVoiceMode() {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (micGranted) {
            startLiveSession(LiveMode.VOICE)
        } else {
            permissionPermanentlyDenied = false
            pendingPermissionTarget = PendingPermissionTarget.VOICE
            showRationaleDialogFor = PendingPermissionTarget.VOICE
        }
    }

    fun requestCameraMode() {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val camGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED

        if (micGranted && camGranted) {
            startLiveSession(LiveMode.CAMERA)
        } else {
            permissionPermanentlyDenied = false
            pendingPermissionTarget = PendingPermissionTarget.CAMERA
            showRationaleDialogFor = PendingPermissionTarget.CAMERA
        }
    }

    fun triggerLocalPlay(
        mood: LordRamRenderer.Mood,
        message: String,
        playChime: Boolean = false,
        speakLine: Boolean = true,
    ) {
        if (liveMode != LiveMode.NONE) return
        offlineMood = mood
        localSpeechBubble = message
        reactionNonce += 1
        if (playChime) {
            scope.launch {
                offlineChimeEnergy = 0.65f
                LiveAudioPipeline().playJoyfulChime()
                offlineChimeEnergy = 0f
            }
        }
        if (speakLine) {
            narrator.speak(message)
        }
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
                    onBack = { activeScreen = ActiveScreen.HOME },
                    onTalkAboutStory = { story: HindiStory ->
                        activeScreen = ActiveScreen.HOME
                        val storyCtx =
                            "The child just listened to the Hindi story '${story.titleHindi}' (${story.subtitleHindi}). Moral: ${story.moralHindi}. Talk warmly with them about this story in simple Hindi!"
                        val opening =
                            "वाह! अभी हमने '${story.titleHindi}' कहानी पढ़ी। बताओ बच्चों, तुम्हें इस कहानी में सबसे अच्छा क्या लगा?"
                        val micGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED

                        if (settingsStore.getGeminiApiKey().isNotBlank() && micGranted) {
                            pendingStoryContext = storyCtx
                            pendingStoryOpening = opening
                            startLiveSession(LiveMode.VOICE)
                        } else {
                            pendingStoryContext = storyCtx
                            pendingStoryOpening = opening
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.BLESSING,
                                message = "${story.titleHindi} की प्यारी सीख: ${story.moralHindi}",
                                playChime = true,
                                speakLine = true,
                            )
                        }
                    },
                )
            }

            ActiveScreen.HOME -> {
                val effectiveMood = when {
                    liveMode != LiveMode.NONE -> when (liveState) {
                        GeminiLiveClient.ConnectionState.LISTENING -> LordRamRenderer.Mood.LISTENING
                        GeminiLiveClient.ConnectionState.SPEAKING -> LordRamRenderer.Mood.SPEAKING
                        else -> offlineMood ?: LordRamRenderer.Mood.IDLE
                    }
                    ttsSpeaking -> LordRamRenderer.Mood.SPEAKING
                    else -> offlineMood ?: LordRamRenderer.Mood.IDLE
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
                    userTranscript = userTranscript,
                    ramTranscript = ramTranscript,
                    localSpeechBubble = localSpeechBubble,
                    frameTimeMs = frameTimeMs,
                    effectiveMood = effectiveMood,
                    effectiveEnergy = effectiveEnergy,
                    onOpenParentSettings = { showParentSettings = true },
                    onOpenAbout = { showAboutDialog = true },
                    onOpenStories = {
                        stopLiveSession()
                        narrator.stop()
                        activeScreen = ActiveScreen.STORIES
                    },
                    onVoiceMode = { requestVoiceMode() },
                    onCameraMode = { requestCameraMode() },
                    onStopLive = { stopLiveSession() },
                    onCameraFrame = { jpeg -> geminiClient.sendCameraFrame(jpeg) },
                    onTapZone = { zone ->
                        if (liveMode != LiveMode.NONE) {
                            val prompt = when (zone) {
                                LordRamRenderer.TouchZone.CROWN ->
                                    "The child playfully tapped your golden crown! Giggle warmly and give a sweet one-line blessing in Hindi."
                                LordRamRenderer.TouchZone.FACE ->
                                    "The child gently tickled your cheeks! Laugh cheerfully with them in Hindi."
                                LordRamRenderer.TouchZone.BOW_HAND ->
                                    "The child tapped your bow! Share a quick, encouraging line about being gentle and brave."
                                LordRamRenderer.TouchZone.HEART ->
                                    "The child tapped your heart! Express warm friendship and ask how their day is going."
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
                                "Laugh joyfully together with the child and share a cute one-line riddle or cheerful rhyme in Hindi!",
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
                                "Give a warm, encouraging Bal Ram blessing to help the child be kind, happy, and curious today.",
                            )
                        } else {
                            triggerLocalPlay(
                                mood = LordRamRenderer.Mood.BLESSING,
                                message = crownGreeting,
                                playChime = true,
                            )
                        }
                    },
                    onQuickAskStory = {
                        if (liveMode != LiveMode.NONE) {
                            geminiClient.sendTextPrompt(
                                "Tell a super short, magical 3-sentence interactive mini story in simple Hindi and ask what I think!",
                            )
                        } else {
                            stopLiveSession()
                            narrator.stop()
                            activeScreen = ActiveScreen.STORIES
                        }
                    },
                )
            }
        }
    }

    // Parent Gate + Settings Dialog
    if (showParentSettings) {
        ParentSettingsDialog(
            store = settingsStore,
            onDismiss = { showParentSettings = false },
            onSaved = { msg ->
                hasApiKey = settingsStore.hasCustomOrBuildKey()
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            },
        )
    }

    // Prompt parents when Voice/Camera Live needs a Gemini API Key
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

    // Runtime Permission Rationale / App Settings Dialog (RECORD_AUDIO / CAMERA)
    if (showRationaleDialogFor != PendingPermissionTarget.NONE) {
        val isCamera = showRationaleDialogFor == PendingPermissionTarget.CAMERA
        AlertDialog(
            onDismissRequest = { showRationaleDialogFor = PendingPermissionTarget.NONE },
            containerColor = Color(0xFFFFF8EC),
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = stringResource(
                        if (isCamera) R.string.cam_perm_title else R.string.mic_perm_title,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A2105),
                )
            },
            text = {
                Text(
                    text = stringResource(
                        if (isCamera) R.string.cam_perm_body else R.string.mic_perm_body,
                    ),
                    color = Color(0xFF5D3A1A),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = showRationaleDialogFor
                        showRationaleDialogFor = PendingPermissionTarget.NONE
                        if (permissionPermanentlyDenied) {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            context.startActivity(intent)
                        } else if (target == PendingPermissionTarget.CAMERA) {
                            camAndMicLauncher.launch(
                                arrayOf(
                                    Manifest.permission.RECORD_AUDIO,
                                    Manifest.permission.CAMERA,
                                ),
                            )
                        } else {
                            singleMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                TextButton(onClick = { showRationaleDialogFor = PendingPermissionTarget.NONE }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }

    // About Dialog with Developer Details (Nithin Rajput) & Build Version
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

@Composable
private fun HomeStageScreen(
    liveMode: LiveMode,
    liveState: GeminiLiveClient.ConnectionState,
    liveError: String?,
    hasApiKey: Boolean,
    userTranscript: String,
    ramTranscript: String,
    localSpeechBubble: String,
    frameTimeMs: Long,
    effectiveMood: LordRamRenderer.Mood,
    effectiveEnergy: Float,
    onOpenParentSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenStories: () -> Unit,
    onVoiceMode: () -> Unit,
    onCameraMode: () -> Unit,
    onStopLive: () -> Unit,
    onCameraFrame: (ByteArray) -> Unit,
    onTapZone: (LordRamRenderer.TouchZone) -> Unit,
    onQuickLaugh: () -> Unit,
    onQuickBlessing: () -> Unit,
    onQuickAskStory: () -> Unit,
) {
    val balRamCd = stringResource(R.string.cd_bal_ram)

    val statusText = when {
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
        hasApiKey -> stringResource(R.string.status_ready)
        else -> stringResource(R.string.status_offline_fun)
    }

    val statusChipBg = when {
        liveState == GeminiLiveClient.ConnectionState.ERROR -> Color(0xFFFFD6D6)
        liveState == GeminiLiveClient.ConnectionState.SPEAKING -> Color(0xFFFFD97D)
        liveState == GeminiLiveClient.ConnectionState.LISTENING -> Color(0xFFD9F9D9)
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
        // Royal Top Bar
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
            IconButton(
                onClick = onOpenParentSettings,
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(0xFFFFFDF7), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = Color(0xFF6B3A10),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onOpenAbout,
                modifier = Modifier
                    .size(42.dp)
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

        // Status Pill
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

        // Talking-Tom-style Speech Bubble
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
            }
        }

        // Main Interactive Bal Ram Stage + Floating PiP Camera Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = balRamCd }
                    .pointerInput(liveMode) {
                        detectTapGestures { offset ->
                            val zone = LordRamRenderer.hitTestZone(
                                x = offset.x,
                                y = offset.y,
                                width = size.width.toFloat(),
                                height = size.height.toFloat(),
                            )
                            onTapZone(zone)
                        }
                    },
            ) {
                LordRamRenderer.draw(
                    canvas = drawContext.canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    timeMs = frameTimeMs,
                    voiceEnergy = effectiveEnergy,
                    mood = effectiveMood,
                )
            }

            // Floating PiP Camera Preview when Camera Mode is active
            androidx.compose.animation.AnimatedVisibility(
                visible = liveMode == LiveMode.CAMERA,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 4.dp),
            ) {
                Card(
                    modifier = Modifier.size(width = 110.dp, height = 148.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(2.5.dp, Color(0xFFFFC107)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                ) {
                    CameraPreviewBox(
                        onFrameJpeg = onCameraFrame,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Playful Talking-Tom Quick Reaction Chips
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
                label = stringResource(R.string.btn_ask_story),
                icon = Icons.Rounded.AutoAwesome,
                onClick = onQuickAskStory,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Primary Mode Dock (Voice / Camera / Stories — or Live End Chat Controls)
        if (liveMode == LiveMode.NONE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryModeCard(
                    title = stringResource(R.string.mode_voice),
                    icon = Icons.Rounded.Mic,
                    bgColor = Color(0xFFD97706),
                    contentColor = Color.White,
                    onClick = onVoiceMode,
                    modifier = Modifier.weight(1f),
                )
                PrimaryModeCard(
                    title = stringResource(R.string.mode_camera),
                    icon = Icons.Rounded.Videocam,
                    bgColor = Color(0xFFB45309),
                    contentColor = Color.White,
                    onClick = onCameraMode,
                    modifier = Modifier.weight(1f),
                )
                PrimaryModeCard(
                    title = stringResource(R.string.mode_stories),
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    bgColor = Color(0xFFFFFDF7),
                    contentColor = Color(0xFF5D2906),
                    borderColor = Color(0xFFE1AA44),
                    onClick = onOpenStories,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onStopLive,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC62828),
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_stop_live),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (liveMode == LiveMode.VOICE) {
                    FilledTonalButton(
                        onClick = onCameraMode,
                        modifier = Modifier.height(54.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFFFFE09A),
                            contentColor = Color(0xFF4A2105),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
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
            .height(68.dp)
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
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

package com.nitinindore99.khilkhil.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nitinindore99.khilkhil.BuildConfig
import com.nitinindore99.khilkhil.R
import com.nitinindore99.khilkhil.audio.AudioFeatureExtractor
import com.nitinindore99.khilkhil.audio.LaughDetector
import com.nitinindore99.khilkhil.audio.LaughRecorder
import com.nitinindore99.khilkhil.data.CreatureEntity
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.renderer.EggRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private enum class HatchUiState { IDLE, RECORDING, ANALYZING, CRACKING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HatchScreen(
    zooCount: Int,
    onOpenZoo: () -> Unit,
    onOpenMix: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDebugGallery: () -> Unit,
    onCreatureHatched: (CreatureEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var uiState by remember { mutableStateOf(HatchUiState.IDLE) }
    var capturePhase by remember { mutableStateOf(LaughRecorder.CapturePhase.NOISE) }
    var captureProgress by remember { mutableFloatStateOf(0f) }
    var liveEnergy by remember { mutableFloatStateOf(0f) }
    var giggleAmount by remember { mutableFloatStateOf(0f) }
    var crackTarget by remember { mutableFloatStateOf(0f) }
    val crackProgress by animateFloatAsState(
        targetValue = crackTarget,
        animationSpec = tween(durationMillis = 800),
        label = "egg_crack"
    )

    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isNoisyRoom by remember { mutableStateOf(false) }
    var showMicPermissionDialog by remember { mutableStateOf(false) }
    var micDeniedOnce by remember { mutableStateOf(false) }

    var timeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            withFrameMillis { timeMs = System.currentTimeMillis() - start }
        }
    }

    val notLaughMsg = "${stringResource(R.string.not_a_laugh_title)} ${stringResource(R.string.not_a_laugh_body)}"
    val quietMsg = stringResource(R.string.not_a_laugh_quiet)

    suspend fun processSamples(
        creatureId: String,
        samples: ShortArray,
        noiseFloor: Float,
        savedWav: File?
    ) {
        uiState = HatchUiState.ANALYZING
        isNoisyRoom = noiseFloor >= AudioFeatureExtractor.NOISY_ROOM_THRESHOLD
        val (features, contour) = AudioFeatureExtractor.extract(samples, noiseFloor)
        val detection = LaughDetector.detect(context, samples, features)

        if (!detection.isLaugh) {
            savedWav?.delete()
            uiState = HatchUiState.IDLE
            feedbackMessage = when (detection.rejectReason) {
                LaughDetector.RejectReason.TOO_QUIET -> quietMsg
                else -> notLaughMsg
            }
            // Egg giggles and asks again — NEVER cracks manually!
            giggleAmount = 1f
            LaughRecorder.playEggGiggleChime()
            delay(1300)
            giggleAmount = 0f
            return
        }

        // Valid laugh! Crack the egg and hatch!
        feedbackMessage = null
        uiState = HatchUiState.CRACKING
        crackTarget = 1f
        delay(850)

        val laughType = AudioFeatureExtractor.classifyLaughType(features, contour)
        var seed = System.currentTimeMillis() xor (features.medianPitchHz.toBits().toLong() shl 16)
        for (i in 0 until minOf(samples.size, 256) step 8) {
            seed = seed * 31L + samples[i]
        }
        val dna = CreatureDna.fromAudio(seed, features, contour, laughType)
        val entity = CreatureEntity(
            id = creatureId,
            seed = dna.seed,
            qrDna = dna.toQrString(),
            name = dna.name,
            laughTypeName = dna.laughType.name,
            generation = dna.generation,
            isRare = dna.isRare,
            parent1Name = null,
            parent2Name = null,
            parent1Qr = null,
            parent2Qr = null,
            audioFilePath = savedWav?.absolutePath,
            createdAtMs = System.currentTimeMillis()
        )
        crackTarget = 0f
        uiState = HatchUiState.IDLE
        onCreatureHatched(entity)
    }

    fun startRecordingFlow() {
        if (uiState != HatchUiState.IDLE) return
        feedbackMessage = null
        isNoisyRoom = false
        uiState = HatchUiState.RECORDING
        val id = UUID.randomUUID().toString()
        scope.launch {
            try {
                val res = LaughRecorder.recordLaugh(
                    context = context,
                    creatureId = id,
                    onPhaseChange = { capturePhase = it },
                    onProgress = { captureProgress = it },
                    onLiveEnergy = { liveEnergy = it }
                )
                processSamples(id, res.samples, res.noiseFloorRms, res.savedWavFile)
            } catch (_: Exception) {
                uiState = HatchUiState.IDLE
                liveEnergy = 0f
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showMicPermissionDialog = false
            startRecordingFlow()
        } else {
            micDeniedOnce = true
            showMicPermissionDialog = true
        }
    }

    // Debug-only WAV loader for emulator testing without a mic
    val wavPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val id = UUID.randomUUID().toString()
            scope.launch {
                val samples = context.contentResolver.openInputStream(uri)?.use {
                    AudioFeatureExtractor.readWavAs16kMono(it)
                } ?: ShortArray(0)
                if (samples.isNotEmpty()) {
                    val savedWav = LaughRecorder.saveWavToPrivateStorage(context, id, samples)
                    processSamples(id, samples, 0.01f, savedWav)
                }
            }
        }
    }

    val eggCd = stringResource(R.string.cd_egg)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                actions = {
                    IconButton(onClick = onOpenMix) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = stringResource(R.string.nav_mix)
                        )
                    }
                    IconButton(onClick = onOpenZoo) {
                        BadgedBox(
                            badge = {
                                if (zooCount > 0) {
                                    Badge { Text(zooCount.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pets,
                                contentDescription = stringResource(R.string.nav_zoo)
                            )
                        }
                    }
                    IconButton(onClick = onOpenAbout) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(R.string.cd_about)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.egg_pitch),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
            )

            AnimatedVisibility(visible = isNoisyRoom) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3CD)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.noisy_room_tip),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Full-screen wobbling egg canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .semantics { contentDescription = eggCd },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { c ->
                        EggRenderer.drawEgg(
                            canvas = c.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            timeMs = timeMs,
                            energy = liveEnergy,
                            crackProgress = crackProgress,
                            giggleAmount = giggleAmount
                        )
                    }
                }
            }

            // Live status or giggle feedback (TalkBack liveRegion)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                contentAlignment = Alignment.Center
            ) {
                when (uiState) {
                    HatchUiState.RECORDING -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (capturePhase == LaughRecorder.CapturePhase.NOISE) {
                                    stringResource(R.string.phase_measuring_noise)
                                } else {
                                    stringResource(R.string.phase_laugh_now)
                                },
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { captureProgress },
                                modifier = Modifier
                                    .fillMaxWidth(0.78f)
                                    .height(8.dp)
                            )
                        }
                    }
                    HatchUiState.ANALYZING -> {
                        Text(
                            text = stringResource(R.string.phase_analyzing),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    HatchUiState.CRACKING -> {
                        Text(
                            text = stringResource(R.string.hatched_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HatchUiState.IDLE -> {
                        feedbackMessage?.let { msg ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEAE4)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Big "Laugh!" mic button
            Button(
                enabled = uiState == HatchUiState.IDLE,
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        startRecordingFlow()
                    } else {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(72.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (uiState == HatchUiState.IDLE) {
                        stringResource(R.string.btn_laugh)
                    } else {
                        stringResource(R.string.btn_listening)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        enabled = uiState == HatchUiState.IDLE,
                        onClick = { wavPicker.launch(arrayOf("audio/*", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.debug_load_wav),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenDebugGallery,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.debug_gallery),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showMicPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showMicPermissionDialog = false },
            title = { Text(stringResource(R.string.mic_permission_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.mic_permission_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMicPermissionDialog = false
                        if (micDeniedOnce) {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        } else {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                ) {
                    Text(
                        if (micDeniedOnce) stringResource(R.string.btn_open_settings)
                        else stringResource(R.string.btn_grant_permission)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showMicPermissionDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

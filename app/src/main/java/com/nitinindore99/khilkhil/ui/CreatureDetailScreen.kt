package com.nitinindore99.khilkhil.ui

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nitinindore99.khilkhil.R
import com.nitinindore99.khilkhil.audio.CreatureSongPlayer
import com.nitinindore99.khilkhil.audio.LaughRecorder
import com.nitinindore99.khilkhil.data.CreatureEntity
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.renderer.CreatureRenderer
import com.nitinindore99.khilkhil.share.ShareHelper
import com.nitinindore99.khilkhil.share.VideoExporter
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatureDetailScreen(
    entity: CreatureEntity,
    isJustHatched: Boolean,
    onRenameAndSave: (String) -> Unit,
    onDelete: (() -> Unit)?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dna = remember(entity.qrDna) { entity.toDna() } ?: return
    val wavFile = remember(entity.audioFilePath) {
        entity.audioFilePath?.let { File(it) }?.takeIf { it.exists() }
    }

    var nameInput by remember(entity.id) { mutableStateOf(dna.name) }
    var liveEnergy by remember { mutableFloatStateOf(0f) }
    var isPlaying by remember { mutableStateOf(false) }
    var includeRealVoice by remember(wavFile) { mutableStateOf(wavFile != null) }
    var exportProgress by remember { mutableStateOf<Float?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var timeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            withFrameMillis { timeMs = System.currentTimeMillis() - start }
        }
    }

    // On hatch: bounce to user's real laugh first (if present), then sing!
    LaunchedEffect(entity.id, isJustHatched) {
        if (isJustHatched) {
            isPlaying = true
            try {
                if (wavFile != null) {
                    LaughRecorder.playLaughWithEnergy(wavFile) { e -> liveEnergy = e }
                }
                CreatureSongPlayer.playSong(dna) { beat -> liveEnergy = beat }
            } finally {
                liveEnergy = 0f
                isPlaying = false
            }
        }
    }

    val laughLabel = stringResource(dna.laughType.labelRes)
    val laughDesc = stringResource(dna.laughType.descRes)
    val appName = stringResource(R.string.app_name)
    val endHeadline = stringResource(R.string.video_end_card_headline)
    val qrPrompt = stringResource(R.string.qr_card_prompt)
    val creatureCd = stringResource(R.string.cd_creature, nameInput, laughLabel)

    val idleEnergy = (0.20f + 0.12f * sin(timeMs / 420.0)).toFloat()
    val shownEnergy = maxOf(liveEnergy, idleEnergy)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isJustHatched) {
                            if (dna.generation > 1) stringResource(R.string.baby_hatched_title)
                            else stringResource(R.string.hatched_title)
                        } else nameInput,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (onDelete != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.btn_delete)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Creature stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .semantics { contentDescription = creatureCd }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { c ->
                        CreatureRenderer.draw(
                            canvas = c.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            dna = dna.copy(name = nameInput.ifBlank { dna.name }),
                            timeMs = timeMs,
                            energy = shownEnergy
                        )
                    }
                }
            }

            // Laugh type & Rare badge
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (dna.isRare) Color(0xFFFFF4CC) else Color.White
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (dna.isRare) {
                        Text(
                            text = stringResource(R.string.rare_golden_badge),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFD48806),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = "${dna.laughType.emoji} $laughLabel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = laughDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    )
                    if (dna.generation > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.generation_label, dna.generation),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Replay / Sing controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (wavFile != null) {
                    OutlinedButton(
                        enabled = !isPlaying,
                        onClick = {
                            scope.launch {
                                isPlaying = true
                                try {
                                    LaughRecorder.playLaughWithEnergy(wavFile) { liveEnergy = it }
                                    CreatureSongPlayer.playSong(dna) { liveEnergy = it }
                                } finally {
                                    liveEnergy = 0f
                                    isPlaying = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_replay))
                    }
                }
                OutlinedButton(
                    enabled = !isPlaying,
                    onClick = {
                        scope.launch {
                            isPlaying = true
                            try {
                                CreatureSongPlayer.playSong(dna) { liveEnergy = it }
                            } finally {
                                liveEnergy = 0f
                                isPlaying = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.btn_sing))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Name editor + Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 20) nameInput = it },
                    label = { Text(stringResource(R.string.name_creature_label)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val cleaned = nameInput.trim().ifBlank { dna.name }
                        nameInput = cleaned
                        onRenameAndSave(cleaned)
                        Toast.makeText(context, "✓ $cleaned", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.btn_save_zoo))
                }
            }

            // Family tree if mixed baby
            val p1Dna = remember(entity.parent1Qr) { entity.parent1Qr?.let { CreatureDna.fromQrString(it) } }
            val p2Dna = remember(entity.parent2Qr) { entity.parent2Qr?.let { CreatureDna.fromQrString(it) } }
            if (dna.parentNames.isNotEmpty() || (p1Dna != null && p2Dna != null)) {
                Spacer(modifier = Modifier.height(14.dp))
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.family_tree_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (p1Dna != null && p2Dna != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MiniParentBadge(p1Dna, timeMs)
                                Text("+", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                MiniParentBadge(p2Dna, timeMs)
                                Text("→", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                MiniParentBadge(dna.copy(name = nameInput), timeMs)
                            }
                        } else if (dna.parentNames.size >= 2) {
                            Text(
                                text = stringResource(
                                    R.string.parents_label,
                                    dna.parentNames[0],
                                    dna.parentNames[1]
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Sharing section (Video MP4 + Still QR Card)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (wavFile != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (includeRealVoice) {
                                    stringResource(R.string.toggle_real_voice)
                                } else {
                                    stringResource(R.string.toggle_song_only)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Switch(
                                checked = includeRealVoice,
                                onCheckedChange = { includeRealVoice = it }
                            )
                        }
                    }

                    if (exportProgress != null) {
                        LinearProgressIndicator(
                            progress = { exportProgress ?: 0f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(R.string.exporting_video),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Button(
                        enabled = exportProgress == null,
                        onClick = {
                            val currentDna = dna.copy(name = nameInput.ifBlank { dna.name })
                            scope.launch {
                                exportProgress = 0.02f
                                try {
                                    val mp4 = VideoExporter.exportMp4(
                                        context = context,
                                        dna = currentDna,
                                        laughWavFile = wavFile,
                                        includeRealVoice = includeRealVoice && wavFile != null,
                                        laughTypeLabel = laughLabel,
                                        endCardHeadline = endHeadline,
                                        appName = appName,
                                        onProgress = { exportProgress = it }
                                    )
                                    ShareHelper.shareFile(context, mp4, "video/mp4", appName)
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        context,
                                        e.localizedMessage ?: "Export failed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } finally {
                                    exportProgress = null
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_share_video))
                    }

                    OutlinedButton(
                        onClick = {
                            val currentDna = dna.copy(name = nameInput.ifBlank { dna.name })
                            val cardBmp = ShareHelper.renderQrCardBitmap(
                                dna = currentDna,
                                laughTypeLabel = laughLabel,
                                mixPrompt = qrPrompt,
                                appName = appName
                            )
                            ShareHelper.shareImageBitmap(
                                context = context,
                                bitmap = cardBmp,
                                filename = "khilkhil_qr_${currentDna.seed}.png",
                                chooserTitle = qrPrompt
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_share_qr_card))
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_confirm_title, nameInput)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text(stringResource(R.string.btn_delete), color = Color(0xFFD32F2F))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun MiniParentBadge(dna: CreatureDna, timeMs: Long) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(56.dp)) {
            drawIntoCanvas { c ->
                CreatureRenderer.draw(c.nativeCanvas, size.width, size.height, dna, timeMs, 0.35f)
            }
        }
        Text(
            text = dna.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

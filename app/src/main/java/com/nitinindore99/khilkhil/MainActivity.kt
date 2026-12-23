package com.nitinindore99.khilkhil

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nitinindore99.khilkhil.data.CreatureEntity
import com.nitinindore99.khilkhil.data.CreatureRepository
import com.nitinindore99.khilkhil.data.KhilkhilDatabase
import com.nitinindore99.khilkhil.model.CreatureDna
import com.nitinindore99.khilkhil.renderer.CreatureRenderer
import com.nitinindore99.khilkhil.share.QrCodec
import com.nitinindore99.khilkhil.ui.CreatureDetailScreen
import com.nitinindore99.khilkhil.ui.HatchScreen
import com.nitinindore99.khilkhil.ui.MixScreen
import com.nitinindore99.khilkhil.ui.QrScannerScreen
import com.nitinindore99.khilkhil.ui.ZooScreen
import com.nitinindore99.khilkhil.ui.decodeSafeBitmapFromUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.sin

private val KhilkhilColorScheme = lightColorScheme(
    primary = Color(0xFFFF7A59),
    onPrimary = Color.White,
    secondary = Color(0xFF6C5CE7),
    background = Color(0xFFFFF8F2),
    surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF2D2438),
    onSurface = Color(0xFF2D2438)
)

private sealed interface Screen {
    data object Hatch : Screen
    data class Detail(val entity: CreatureEntity, val justHatched: Boolean) : Screen
    data object Zoo : Screen
    data object Mix : Screen
    data object QrScanner : Screen
    data object DebugGallery : Screen
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: CreatureRepository
    private var incomingFriendDna by mutableStateOf<CreatureDna?>(null)
    private var pendingScreen by mutableStateOf<Screen?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = KhilkhilDatabase.getInstance(this)
        repository = CreatureRepository(db.creatureDao())
        handleIncomingShareIntent(intent)

        setContent {
            MaterialTheme(colorScheme = KhilkhilColorScheme) {
                val creatures by repository.allCreatures.collectAsStateWithLifecycle(initialValue = emptyList())
                val scope = rememberCoroutineScope()
                var screen by remember { mutableStateOf<Screen>(Screen.Hatch) }
                var showAbout by remember { mutableStateOf(false) }

                LaunchedEffect(pendingScreen) {
                    pendingScreen?.let {
                        screen = it
                        pendingScreen = null
                    }
                }

                BackHandler(enabled = screen != Screen.Hatch) {
                    screen = when (screen) {
                        Screen.QrScanner -> Screen.Mix
                        is Screen.Detail -> if ((screen as Screen.Detail).justHatched) Screen.Hatch else Screen.Zoo
                        else -> Screen.Hatch
                    }
                }

                when (val cur = screen) {
                    Screen.Hatch -> {
                        HatchScreen(
                            zooCount = creatures.size,
                            onOpenZoo = { screen = Screen.Zoo },
                            onOpenMix = { screen = Screen.Mix },
                            onOpenAbout = { showAbout = true },
                            onOpenDebugGallery = { screen = Screen.DebugGallery },
                            onCreatureHatched = { entity ->
                                scope.launch {
                                    repository.save(entity)
                                    screen = Screen.Detail(entity, justHatched = true)
                                }
                            }
                        )
                    }
                    is Screen.Detail -> {
                        val liveEntity = creatures.find { it.id == cur.entity.id } ?: cur.entity
                        CreatureDetailScreen(
                            entity = liveEntity,
                            isJustHatched = cur.justHatched,
                            onRenameAndSave = { newName ->
                                scope.launch {
                                    val updated = repository.rename(liveEntity, newName)
                                    screen = Screen.Detail(updated, justHatched = cur.justHatched)
                                }
                            },
                            onDelete = {
                                scope.launch {
                                    repository.deleteWithAudio(liveEntity)
                                    screen = Screen.Zoo
                                }
                            },
                            onBack = {
                                screen = if (cur.justHatched) Screen.Hatch else Screen.Zoo
                            }
                        )
                    }
                    Screen.Zoo -> {
                        ZooScreen(
                            creatures = creatures,
                            onSelectCreature = { entity ->
                                screen = Screen.Detail(entity, justHatched = false)
                            },
                            onBack = { screen = Screen.Hatch }
                        )
                    }
                    Screen.Mix -> {
                        MixScreen(
                            creatures = creatures,
                            incomingFriendDna = incomingFriendDna,
                            onClearIncomingFriend = { incomingFriendDna = null },
                            onOpenScanner = { screen = Screen.QrScanner },
                            onBabyHatched = { babyDna, p1Qr, p2Qr ->
                                val babyEntity = CreatureEntity(
                                    id = UUID.randomUUID().toString(),
                                    seed = babyDna.seed,
                                    qrDna = babyDna.toQrString(),
                                    name = babyDna.name,
                                    laughTypeName = babyDna.laughType.name,
                                    generation = babyDna.generation,
                                    isRare = babyDna.isRare,
                                    parent1Name = babyDna.parentNames.getOrNull(0),
                                    parent2Name = babyDna.parentNames.getOrNull(1),
                                    parent1Qr = p1Qr,
                                    parent2Qr = p2Qr,
                                    audioFilePath = null,
                                    createdAtMs = System.currentTimeMillis()
                                )
                                scope.launch {
                                    repository.save(babyEntity)
                                    screen = Screen.Detail(babyEntity, justHatched = true)
                                }
                            },
                            onBack = { screen = Screen.Hatch }
                        )
                    }
                    Screen.QrScanner -> {
                        QrScannerScreen(
                            onScanned = { friendDna ->
                                incomingFriendDna = friendDna
                                screen = Screen.Mix
                            },
                            onBack = { screen = Screen.Mix }
                        )
                    }
                    Screen.DebugGallery -> {
                        DebugGalleryScreen(onBack = { screen = Screen.Hatch })
                    }
                }

                if (showAbout) {
                    AboutDialog(onDismiss = { showAbout = false })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type?.startsWith("image/") != true) return
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?: return

        lifecycleScope.launch {
            val dna = withContext(Dispatchers.Default) {
                val bmp = decodeSafeBitmapFromUri(this@MainActivity, uri) ?: return@withContext null
                val qrText = QrCodec.decodeFromBitmap(bmp) ?: return@withContext null
                CreatureDna.fromQrString(qrText)
            }
            if (dna != null) {
                incomingFriendDna = dna
                pendingScreen = Screen.Mix
            } else {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.invalid_qr_error),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.about_privacy))
                Spacer(modifier = Modifier.height(4.dp))
                Text(stringResource(R.string.about_dev), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.about_email))
                Text(stringResource(R.string.about_github))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugGalleryScreen(onBack: () -> Unit) {
    var batchSeed by remember { mutableLongStateOf(1000L) }
    val creatures = remember(batchSeed) {
        List(30) { idx -> CreatureDna.randomForPreview(batchSeed + idx * 7919L) }
    }
    var timeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            withFrameMillis { timeMs = System.currentTimeMillis() - start }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.debug_gallery), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { batchSeed += 30000L }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Shuffle")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(creatures, key = { it.seed }) { dna ->
                val energy = (0.35f + 0.25f * sin(timeMs / 400.0 + (dna.seed % 11))).toFloat()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (dna.isRare) Color(0xFFFFF6D6) else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = dna.name }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawIntoCanvas { c ->
                                    CreatureRenderer.draw(
                                        c.nativeCanvas,
                                        size.width,
                                        size.height,
                                        dna,
                                        timeMs,
                                        energy
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${dna.laughType.emoji} ${dna.name}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

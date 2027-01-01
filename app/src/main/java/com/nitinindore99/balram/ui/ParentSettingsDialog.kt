package com.nitinindore99.balram.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.nitinindore99.balram.BuildConfig
import com.nitinindore99.balram.R
import com.nitinindore99.balram.config.RamjiAppConfig
import com.nitinindore99.balram.gemini.ParentSettingsStore
import com.nitinindore99.balram.rust.RustCoreBridge
import kotlinx.coroutines.delay
import java.io.File

private const val GEMINI_API_KEY_URL = "https://aistudio.google.com/apikey"
private const val DEVELOPER_GITHUB_URL = "https://github.com/nitinindore99"

private val VOICE_HINTS = mapOf(
    "Fola" to "Fola (खुशमिज़ाज)",
    "Puck" to "Puck (उत्साही)",
    "Achird" to "Achird (स्नेही)",
    "Sulafat" to "Sulafat (मधुर)",
    "Leda" to "Leda (सरल)",
    "Kore" to "Kore (स्पष्ट)",
)

/**
 * Voice-accessible Settings screen ("Open settings" / "सेटिंग खोलो").
 * Opens the Settings UI directly with Share APK button, clickable Gemini API Key hyperlink,
 * interactive Hindi/English App Guide, Developer Details (Nithin Rajput / GitHub),
 * and an optional multiplication-table (<= 10) Parent Lock button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentSettingsDialog(
    store: ParentSettingsStore,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    var challenge by remember { mutableStateOf(ParentSettingsStore.generateMultiplicationChallenge()) }
    var gateLocked by remember { mutableStateOf(false) }
    var challengeInput by remember { mutableStateOf("") }
    var challengeError by remember { mutableStateOf(false) }
    var lockoutRemainingSec by remember { mutableIntStateOf(store.getGateLockoutRemainingSeconds()) }
    var showGuideExpanded by remember { mutableStateOf(true) }

    LaunchedEffect(lockoutRemainingSec) {
        if (lockoutRemainingSec > 0) {
            delay(1000L)
            lockoutRemainingSec = store.getGateLockoutRemainingSeconds()
            if (lockoutRemainingSec == 0) {
                challenge = ParentSettingsStore.generateMultiplicationChallenge()
                challengeError = false
                challengeInput = ""
            }
        }
    }

    var userNameInput by remember { mutableStateOf(store.getUserName()) }
    var voiceSpeed by remember { mutableFloatStateOf(store.getVoiceSpeed()) }
    var musicEnabled by remember { mutableStateOf(store.isDevotionalMusicEnabled()) }
    var dailyLimitMin by remember { mutableIntStateOf(store.getDailyLimitMinutes()) }

    var apiKeyInput by remember { mutableStateOf(store.getGeminiApiKey()) }
    var showKey by remember { mutableStateOf(false) }
    var selectedVoice by remember { mutableStateOf(store.getSelectedVoice()) }
    var selectedModel by remember { mutableStateOf(store.getSelectedModel()) }

    val questionList = remember {
        mutableStateListOf<String>().apply {
            addAll(store.getCustomQuestions())
        }
    }
    var newQuestionText by remember { mutableStateOf("") }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var editingText by remember { mutableStateOf("") }

    val savedToastText = stringResource(R.string.key_saved_toast)
    val usedMinutesToday = remember { store.getUsedSecondsToday() / 60 }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color(0xFFFFF8EC),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = Color(0xFFC65102),
            )
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (!gateLocked) R.string.parent_settings_title else R.string.parent_gate_title,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A2511),
                )
                if (!gateLocked) {
                    TextButton(
                        onClick = {
                            challenge = ParentSettingsStore.generateMultiplicationChallenge()
                            challengeInput = ""
                            challengeError = false
                            gateLocked = true
                        },
                    ) {
                        Text("Math Lock", fontSize = 12.sp, color = Color(0xFF9A3412))
                    }
                }
            }
        },
        text = {
            if (gateLocked) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.parent_gate_prompt, challenge.a, challenge.b),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4A2511),
                    )
                    OutlinedTextField(
                        value = challengeInput,
                        onValueChange = {
                            challengeInput = it
                            challengeError = false
                        },
                        enabled = lockoutRemainingSec == 0,
                        label = { Text(stringResource(R.string.parent_gate_answer_hint)) },
                        singleLine = true,
                        isError = challengeError || lockoutRemainingSec > 0,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (lockoutRemainingSec > 0) {
                        Text(
                            text = stringResource(R.string.parent_gate_lockout, lockoutRemainingSec),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else if (challengeError) {
                        Text(
                            text = stringResource(R.string.parent_gate_wrong),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Gemini API Key + Direct Hyperlink to Get API Key
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(stringResource(R.string.gemini_key_label)) },
                        placeholder = { Text(stringResource(R.string.gemini_key_hint)) },
                        singleLine = true,
                        visualTransformation = if (showKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = null,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFEFCA),
                        border = BorderStroke(1.dp, Color(0xFFE7C16B)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching { uriHandler.openUri(GEMINI_API_KEY_URL) }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.get_gemini_key_cta),
                                    color = Color(0xFFB45309),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    text = GEMINI_API_KEY_URL,
                                    color = Color(0xFF1D4ED8),
                                    textDecoration = TextDecoration.Underline,
                                    fontSize = 12.sp,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = Color(0xFF1D4ED8),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(
                            onClick = { shareInstalledApk(context) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFFFE082),
                                contentColor = Color(0xFF4A2105),
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_share_apk),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                store.clearGeminiApiKey()
                                apiKeyInput = store.getGeminiApiKey()
                            },
                        ) {
                            Text(stringResource(R.string.btn_clear))
                        }
                    }

                    // 2. App Guide (Voice Commands & Usage)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFF3D6),
                        border = BorderStroke(1.dp, Color(0xFFE7C16B)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showGuideExpanded = !showGuideExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFC65102),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.app_guide_title),
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF4A2506),
                                        fontSize = 14.sp,
                                    )
                                }
                                Text(
                                    text = if (showGuideExpanded) "▲" else "▼",
                                    color = Color(0xFF8C5828),
                                    fontSize = 12.sp,
                                )
                            }
                            if (showGuideExpanded) {
                                Text(
                                    text = stringResource(R.string.app_guide_body),
                                    color = Color(0xFF5D3A1A),
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE7C16B))

                    // 3. User Name & Speech Config
                    OutlinedTextField(
                        value = userNameInput,
                        onValueChange = { userNameInput = it },
                        label = { Text(stringResource(R.string.user_name_label)) },
                        placeholder = { Text(stringResource(R.string.user_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Column {
                        Text(
                            text = stringResource(R.string.voice_speed_label, voiceSpeed),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF4A2511),
                        )
                        Slider(
                            value = voiceSpeed,
                            onValueChange = { voiceSpeed = it },
                            valueRange = RamjiAppConfig.MIN_VOICE_SPEED..RamjiAppConfig.MAX_VOICE_SPEED,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFD97706),
                                activeTrackColor = Color(0xFFD97706),
                            ),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.devotional_music_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF4A2511),
                        )
                        Switch(
                            checked = musicEnabled,
                            onCheckedChange = { musicEnabled = it },
                        )
                    }

                    Text(
                        text = "${stringResource(R.string.daily_limit_label)} (${stringResource(R.string.daily_usage_today, usedMinutesToday)})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4A2511),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RamjiAppConfig.DAILY_LIMIT_MINUTES_OPTIONS.forEach { mins ->
                            FilterChip(
                                selected = dailyLimitMin == mins,
                                onClick = { dailyLimitMin = mins },
                                label = {
                                    Text(
                                        if (mins == 0) {
                                            stringResource(R.string.daily_limit_off)
                                        } else {
                                            stringResource(R.string.daily_limit_mins, mins)
                                        },
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFFD54F),
                                    selectedLabelColor = Color(0xFF4A2105),
                                ),
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE7C16B))

                    // Custom Questions Manager
                    Text(
                        text = stringResource(R.string.custom_questions_label, questionList.size),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4A2511),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = newQuestionText,
                            onValueChange = { newQuestionText = it },
                            placeholder = { Text(stringResource(R.string.new_question_hint), fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                val clean = newQuestionText.trim()
                                if (clean.isNotEmpty()) {
                                    questionList.add(0, clean)
                                    newQuestionText = ""
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add question",
                                tint = Color(0xFFD97706),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        questionList.forEachIndexed { idx, qText ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFFEFCA),
                                border = BorderStroke(1.dp, Color(0xFFE7C16B)),
                            ) {
                                if (editingIndex == idx) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedTextField(
                                            value = editingText,
                                            onValueChange = { editingText = it },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                val updated = editingText.trim()
                                                if (updated.isNotEmpty()) {
                                                    questionList[idx] = updated
                                                }
                                                editingIndex = -1
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Save question",
                                                tint = Color(0xFF15803D),
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = qText,
                                            color = Color(0xFF4A2511),
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                editingIndex = idx
                                                editingText = qText
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit question",
                                                tint = Color(0xFF7C4D25),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (questionList.size > 1) {
                                                    questionList.removeAt(idx)
                                                    if (editingIndex == idx) editingIndex = -1
                                                }
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Delete question",
                                                tint = Color(0xFFB91C1C),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFFE7C16B))

                    Text(
                        text = stringResource(R.string.model_choice_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4A2511),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RamjiAppConfig.SUPPORTED_GEMINI_MODELS.forEach { model ->
                            FilterChip(
                                selected = selectedModel == model,
                                onClick = { selectedModel = model },
                                label = { Text(model) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFFD54F),
                                    selectedLabelColor = Color(0xFF4A2105),
                                ),
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.voice_choice_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4A2511),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RamjiAppConfig.AVAILABLE_VOICES.forEach { voice ->
                            FilterChip(
                                selected = selectedVoice == voice,
                                onClick = { selectedVoice = voice },
                                label = { Text(VOICE_HINTS[voice] ?: voice) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFFD54F),
                                    selectedLabelColor = Color(0xFF4A2105),
                                ),
                            )
                        }
                    }

                    // Screen Pinning Instructions
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFEFCA),
                        border = BorderStroke(1.dp, Color(0xFFE7C16B)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.screen_pinning_title),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF4A2105),
                                fontSize = 13.sp,
                            )
                            Text(
                                text = stringResource(R.string.screen_pinning_steps),
                                color = Color(0xFF6B3A10),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }

                    // 4. Developer Details Card inside Settings (Name + Clickable GitHub URL + Email + Engine)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFFDF8),
                        border = BorderStroke(1.dp, Color(0xFFE7C16B)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_about_heading),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A2506),
                                fontSize = 14.sp,
                            )
                            Text(
                                text = stringResource(R.string.about_developer_name_line),
                                color = Color(0xFF5D3A1A),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "GitHub - $DEVELOPER_GITHUB_URL",
                                color = Color(0xFF1D4ED8),
                                textDecoration = TextDecoration.Underline,
                                fontSize = 13.sp,
                                modifier = Modifier.clickable {
                                    runCatching { uriHandler.openUri(DEVELOPER_GITHUB_URL) }
                                },
                            )
                            Text(
                                text = stringResource(R.string.about_developer_mail_line),
                                color = Color(0xFF5D3A1A),
                                fontSize = 13.sp,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${if (RustCoreBridge.isNativeLoaded) "Rust Core" else "Kotlin"}",
                                color = Color(0xFF8C5828),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (gateLocked) {
                Button(
                    enabled = lockoutRemainingSec == 0,
                    onClick = {
                        if (ParentSettingsStore.verifyMultiplicationChallenge(
                                challenge.a,
                                challenge.b,
                                challengeInput,
                            )
                        ) {
                            store.clearGateFailures()
                            gateLocked = false
                            challengeError = false
                        } else {
                            challengeError = true
                            val triggeredLockout = store.recordGateFailedAttempt()
                            if (triggeredLockout > 0) {
                                lockoutRemainingSec = triggeredLockout
                            } else {
                                challenge = ParentSettingsStore.generateMultiplicationChallenge()
                            }
                            challengeInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White,
                    ),
                ) {
                    Text(stringResource(R.string.btn_allow))
                }
            } else {
                Button(
                    onClick = {
                        store.saveUserName(userNameInput)
                        store.saveVoiceSpeed(voiceSpeed)
                        store.saveDevotionalMusicEnabled(musicEnabled)
                        store.saveDailyLimitMinutes(dailyLimitMin)
                        store.saveCustomQuestions(questionList.toList())
                        store.saveGeminiApiKey(apiKeyInput)
                        store.saveSelectedVoice(selectedVoice)
                        store.saveSelectedModel(selectedModel)
                        onSaved(savedToastText)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White,
                    ),
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.btn_close),
                    color = Color(0xFF7C4D25),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        },
    )
}

private fun shareInstalledApk(context: Context) {
    try {
        val srcApk = File(context.applicationInfo.sourceDir)
        val shareDir = File(context.cacheDir, "shared_apk").apply { mkdirs() }
        val dstApk = File(shareDir, "Ramji-v${BuildConfig.VERSION_NAME}.apk")
        srcApk.copyTo(dstApk, overwrite = true)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            dstApk,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Ramji v${BuildConfig.VERSION_NAME} App APK")
            putExtra(
                Intent.EXTRA_TEXT,
                "Ramji 3D Interactive App APK (by Nithin Rajput • https://github.com/nitinindore99)",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Ramji APK")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Unable to share APK: ${e.localizedMessage ?: "error"}",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

package com.nitinindore99.balram.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nitinindore99.balram.R
import com.nitinindore99.balram.gemini.GeminiLiveProtocol
import com.nitinindore99.balram.gemini.ParentSettingsStore
import kotlin.random.Random

private val VOICE_HINTS = mapOf(
    "Fola" to "Fola (खुशमिज़ाज)",
    "Puck" to "Puck (मस्त & तेज)",
    "Achird" to "Achird (दोस्ताना)",
    "Sulafat" to "Sulafat (मीठी व प्यारी)",
    "Leda" to "Leda (यंग)",
    "Kore" to "Kore (साफ़)",
)

/**
 * Parent-gated dialog protecting Gemini API key & natural voice selection behind an arithmetic puzzle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentSettingsDialog(
    store: ParentSettingsStore,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val numA = remember { Random.nextInt(4, 10) }
    val numB = remember { Random.nextInt(3, 9) }

    var unlocked by remember { mutableStateOf(false) }
    var challengeInput by remember { mutableStateOf("") }
    var challengeError by remember { mutableStateOf(false) }

    var apiKeyInput by remember { mutableStateOf(store.getGeminiApiKey()) }
    var showKey by remember { mutableStateOf(false) }
    var selectedVoice by remember { mutableStateOf(store.getSelectedVoice()) }

    val savedToastText = stringResource(R.string.key_saved_toast)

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
            Text(
                text = stringResource(
                    if (unlocked) R.string.parent_settings_title else R.string.parent_gate_title,
                ),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF4A2511),
            )
        },
        text = {
            if (!unlocked) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.parent_gate_prompt, numA, numB),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF5D3A1A),
                    )
                    OutlinedTextField(
                        value = challengeInput,
                        onValueChange = {
                            challengeInput = it
                            challengeError = false
                        },
                        label = { Text(stringResource(R.string.parent_gate_answer_hint)) },
                        singleLine = true,
                        isError = challengeError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (challengeError) {
                        Text(
                            text = stringResource(R.string.parent_gate_wrong),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        GeminiLiveProtocol.AVAILABLE_VOICES.forEach { voice ->
                            val selected = selectedVoice == voice
                            FilterChip(
                                selected = selected,
                                onClick = { selectedVoice = voice },
                                label = { Text(VOICE_HINTS[voice] ?: voice) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFFD54F),
                                    selectedLabelColor = Color(0xFF4A2105),
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        OutlinedButton(
                            onClick = {
                                store.clearGeminiApiKey()
                                apiKeyInput = store.getGeminiApiKey()
                            },
                        ) {
                            Text(stringResource(R.string.btn_clear))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!unlocked) {
                Button(
                    onClick = {
                        if (ParentSettingsStore.verifyParentChallenge(numA, numB, challengeInput)) {
                            unlocked = true
                            challengeError = false
                        } else {
                            challengeError = true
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
                        store.saveGeminiApiKey(apiKeyInput)
                        store.saveSelectedVoice(selectedVoice)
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

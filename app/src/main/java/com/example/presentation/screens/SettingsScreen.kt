package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.JarvisLanguage
import com.example.presentation.JarvisUiState
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.BorderCyanSubtle
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ProcessingAmber
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SurfaceElevated
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: JarvisUiState,
    onLanguageSelected: (JarvisLanguage) -> Unit,
    onPitchChanged: (Float) -> Unit,
    onRateChanged: (Float) -> Unit,
    onVoiceSelected: (String?) -> Unit,
    onTestVoice: () -> Unit,
    onPreferOfflineChanged: (Boolean) -> Unit,
    onAutoStartChanged: (Boolean) -> Unit,
    onBackgroundListeningChanged: (Boolean) -> Unit,
    onDirectCallChanged: (Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestCallPhone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenVoiceInputSettings: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showVoicePicker by remember { mutableStateOf(false) }
    val settings = uiState.settings
    val perms = uiState.permissions
    val tts = uiState.ttsStatus
    val speech = uiState.speechCapabilities

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, AbyssVoid))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // 1. Language Settings
            SettingsSectionCard(
                title = "Language",
                icon = Icons.Rounded.Language,
            ) {
                JarvisLanguage.entries.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("lang_option_${lang.code}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.language == lang,
                            onClick = { onLanguageSelected(lang) },
                        )
                        Spacer(Modifier.width(4.dp))
                        TextButton(
                            onClick = { onLanguageSelected(lang) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Text(
                    text = "English and Amharic speech recognition depends on installed language packs in your Android speech provider.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 2. Voice Personality & TTS
            SettingsSectionCard(
                title = "Voice & Personality",
                icon = Icons.Rounded.RecordVoiceOver,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Active Voice",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = tts.activeVoiceName.ifBlank { "System Default Female" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    TextButton(
                        onClick = { showVoicePicker = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("choose_voice_button"),
                    ) {
                        Text("Change")
                    }
                }

                // Amharic TTS capability status
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = if (tts.isAmharicAvailable) {
                        SuccessMint.copy(alpha = 0.12f)
                    } else {
                        ProcessingAmber.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (tts.isAmharicAvailable) {
                            SuccessMint.copy(alpha = 0.35f)
                        } else {
                            ProcessingAmber.copy(alpha = 0.35f)
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = if (tts.isAmharicAvailable) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (tts.isAmharicAvailable) SuccessMint else ProcessingAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (tts.isAmharicAvailable) {
                                "Amharic TTS voice detected and ready."
                            } else {
                                tts.fallbackMessage ?: "Amharic TTS voice unavailable. Falling back to on-screen text with English voice notice."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Pitch slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Voice Pitch", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${(settings.voicePitch * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArcCyan,
                        )
                    }
                    Slider(
                        value = settings.voicePitch,
                        onValueChange = onPitchChanged,
                        valueRange = 0.8f..1.35f,
                        modifier = Modifier.testTag("voice_pitch_slider"),
                    )
                }

                // Rate slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Speech Rate", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${(settings.voiceRate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArcCyan,
                        )
                    }
                    Slider(
                        value = settings.voiceRate,
                        onValueChange = onRateChanged,
                        valueRange = 0.75f..1.35f,
                        modifier = Modifier.testTag("voice_rate_slider"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("test_voice_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = AbyssVoid),
                    ) {
                        Text(stringResource(R.string.action_test_voice))
                    }
                    OutlinedButton(
                        onClick = onOpenTtsSettings,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("TTS Packs")
                    }
                }
            }

            // 3. Listening & Offline Controls
            SettingsSectionCard(
                title = "Listening & Privacy",
                icon = Icons.Rounded.Mic,
            ) {
                ToggleRow(
                    title = "Auto-Start Listening",
                    subtitle = "Start listening for \"Hey Jarvis\" when the app opens.",
                    checked = settings.autoStartListening,
                    onCheckedChange = onAutoStartChanged,
                    testTag = "switch_auto_start",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                ToggleRow(
                    title = "Background Listening Service",
                    subtitle = "Runs a foreground microphone service with a persistent notification where Android permits.",
                    checked = settings.backgroundListeningEnabled,
                    onCheckedChange = onBackgroundListeningChanged,
                    testTag = "switch_background_listening",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                ToggleRow(
                    title = "Prefer Offline Speech Recognition",
                    subtitle = "Requests on-device recognition so audio stays private when supported (${speech.activeRecognizerLabel}).",
                    checked = settings.preferOfflineRecognition,
                    onCheckedChange = onPreferOfflineChanged,
                    testTag = "switch_prefer_offline",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                ToggleRow(
                    title = "Direct Calling (Requires CALL_PHONE)",
                    subtitle = if (settings.directCallEnabled) {
                        "After you confirm, places calls directly without opening the dialer."
                    } else {
                        "After you confirm, opens the phone dialer safely."
                    },
                    checked = settings.directCallEnabled,
                    onCheckedChange = onDirectCallChanged,
                    testTag = "switch_direct_call",
                )

                if (!speech.limitationMessage.isNullOrBlank()) {
                    Text(
                        text = speech.limitationMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ProcessingAmber,
                    )
                }

                OutlinedButton(
                    onClick = onOpenVoiceInputSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_voice_settings_button"),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Configure Speech Recognition Engine")
                }
            }

            // 4. Permissions Status
            SettingsSectionCard(
                title = "Permissions Status",
                icon = Icons.Rounded.Security,
            ) {
                PermissionRow(
                    name = "Microphone (RECORD_AUDIO)",
                    purpose = "Needed to hear \"Hey Jarvis\" and voice commands.",
                    granted = perms.microphoneGranted,
                    onGrant = onRequestMic,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PermissionRow(
                    name = "Contacts (READ_CONTACTS)",
                    purpose = "Needed to search contacts by name when calling.",
                    granted = perms.contactsGranted,
                    onGrant = onRequestContacts,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PermissionRow(
                    name = "Direct Calling (CALL_PHONE)",
                    purpose = "Optional. Without it, JARVIS opens the dialer after confirmation.",
                    granted = perms.callPhoneGranted,
                    onGrant = onRequestCallPhone,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PermissionRow(
                    name = "Notifications (POST_NOTIFICATIONS)",
                    purpose = "Shows persistent microphone status during background listening.",
                    granted = perms.notificationsGranted,
                    onGrant = onRequestNotifications,
                )
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Open Android App Permissions")
                }
            }

            // 5. Honest Android Platform Limitations
            SettingsSectionCard(
                title = "Android Platform Notes",
                icon = Icons.Rounded.Info,
            ) {
                Text(
                    text = "• Android SpeechRecognizer is not a hardware DSP wake-word engine. Continuous listening uses gentle restart delays to reduce battery drain and pauses automatically while JARVIS speaks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "• Lock-screen and background microphone access depend on your Android version, OEM battery optimization, and notification permission. Some devices restrict microphone access when locked.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "• All command parsing, time/date, app launching, contacts search, and history run 100% locally with zero paid APIs or cloud servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showVoicePicker) {
        AlertDialog(
            onDismissRequest = { showVoicePicker = false },
            containerColor = MidnightNavy,
            title = { Text("Select TTS Voice") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (tts.availableVoices.isEmpty()) {
                        Text(
                            text = "No extra voices reported by your TTS engine. Install voices in Android TTS Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            RadioButton(
                                selected = settings.selectedVoiceName == null,
                                onClick = {
                                    onVoiceSelected(null)
                                    showVoicePicker = false
                                },
                            )
                            TextButton(
                                onClick = {
                                    onVoiceSelected(null)
                                    showVoicePicker = false
                                },
                            ) {
                                Text("Auto (Preferred Female Voice)")
                            }
                        }
                        tts.availableVoices.forEach { voice ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                RadioButton(
                                    selected = settings.selectedVoiceName == voice.name,
                                    onClick = {
                                        onVoiceSelected(voice.name)
                                        showVoicePicker = false
                                    },
                                )
                                TextButton(
                                    onClick = {
                                        onVoiceSelected(voice.name)
                                        showVoicePicker = false
                                    },
                                ) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoicePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderCyanSubtle.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ArcCyan,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun PermissionRow(
    name: String,
    purpose: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = purpose,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (granted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = SuccessMint,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Granted",
                    style = MaterialTheme.typography.labelMedium,
                    color = SuccessMint,
                )
            }
        } else {
            TextButton(
                onClick = onGrant,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_grant), color = ErrorCoral)
            }
        }
    }
}

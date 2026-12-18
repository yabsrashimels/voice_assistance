package com.example.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AssistantState
import com.example.domain.CommandCategory
import com.example.domain.CommandHistoryItem
import com.example.presentation.JarvisUiState
import com.example.presentation.components.ConfirmationCard
import com.example.presentation.components.JarvisOrb
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.BorderCyanSubtle
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ProcessingAmber
import com.example.ui.theme.SleepingSlate
import com.example.ui.theme.SpeakingViolet
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.SurfaceElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AssistantScreen(
    uiState: JarvisUiState,
    onOrbClick: () -> Unit,
    onToggleListening: () -> Unit,
    onToggleSleep: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onConfirmCall: () -> Unit,
    onSelectContact: (Int) -> Unit,
    onCancelPending: () -> Unit,
    onDismissNotice: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onViewAllHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot
    var showCommandDialog by remember { mutableStateOf(false) }

    val statusText = when (snapshot.state) {
        AssistantState.INITIALIZING -> stringResource(R.string.status_initializing)
        AssistantState.LISTENING_FOR_WAKE -> stringResource(R.string.status_listening)
        AssistantState.WAKE_DETECTED -> stringResource(R.string.status_wake_detected)
        AssistantState.AWAITING_COMMAND -> stringResource(R.string.status_awaiting_command)
        AssistantState.PROCESSING -> stringResource(R.string.status_processing)
        AssistantState.AWAITING_CONFIRMATION -> stringResource(R.string.status_awaiting_confirmation)
        AssistantState.SPEAKING -> stringResource(R.string.status_speaking)
        AssistantState.SLEEPING -> stringResource(R.string.status_sleeping)
        AssistantState.PAUSED -> stringResource(R.string.status_paused)
        AssistantState.ERROR -> stringResource(R.string.status_error)
    }

    val statusAccent = when (snapshot.state) {
        AssistantState.LISTENING_FOR_WAKE,
        AssistantState.WAKE_DETECTED,
        AssistantState.AWAITING_COMMAND,
        -> ArcCyan
        AssistantState.SPEAKING -> SpeakingViolet
        AssistantState.PROCESSING,
        AssistantState.AWAITING_CONFIRMATION,
        -> ProcessingAmber
        AssistantState.ERROR -> ErrorCoral
        AssistantState.SLEEPING, AssistantState.PAUSED -> SleepingSlate
        AssistantState.INITIALIZING -> ElectricBlue
    }

    val isListeningActive = snapshot.state != AssistantState.PAUSED &&
        snapshot.state != AssistantState.ERROR

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MidnightNavy,
                        AbyssVoid,
                        AbyssVoid,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Compact live privacy / engine badge
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (uiState.settings.preferOfflineRecognition) BorderCyanSubtle else MaterialTheme.colorScheme.outline,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (snapshot.isBackgroundServiceRunning) SuccessMint else statusAccent,
                                ),
                        )
                        Text(
                            text = when {
                                snapshot.isBackgroundServiceRunning -> "BG ON"
                                uiState.speechCapabilities.isOnDeviceAvailable -> "OFFLINE"
                                else -> uiState.settings.language.code.uppercase()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Permission or limitation banner
            AnimatedVisibility(
                visible = !uiState.permissions.microphoneGranted || !snapshot.noticeBanner.isNullOrBlank(),
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = if (!uiState.permissions.microphoneGranted) {
                        ErrorCoral.copy(alpha = 0.14f)
                    } else {
                        SurfaceElevated
                    },
                    border = BorderStroke(
                        1.dp,
                        if (!uiState.permissions.microphoneGranted) {
                            ErrorCoral.copy(alpha = 0.45f)
                        } else {
                            BorderCyanSubtle
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (!uiState.permissions.microphoneGranted) ErrorCoral else ArcCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (!uiState.permissions.microphoneGranted) {
                                "Microphone access is required for hands-free \"Hey Jarvis\" detection."
                            } else {
                                snapshot.noticeBanner.orEmpty()
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (!uiState.permissions.microphoneGranted) {
                            TextButton(
                                onClick = onRequestMicPermission,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("banner_grant_mic_button"),
                            ) {
                                Text(stringResource(R.string.action_grant))
                            }
                        } else {
                            IconButton(
                                onClick = onDismissNotice,
                                modifier = Modifier.testTag("dismiss_notice_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close_dialog),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Central Hero Orb
            JarvisOrb(
                state = snapshot.state,
                audioLevelRms = snapshot.audioLevelRms,
                onClick = onOrbClick,
                modifier = Modifier.fillMaxWidth(0.72f),
            )

            Spacer(Modifier.height(16.dp))

            // Status Indicator
            Text(
                text = statusText,
                style = MaterialTheme.typography.headlineSmall,
                color = statusAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("assistant_status_text"),
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = when {
                    snapshot.partialTranscript.isNotBlank() -> "\"${snapshot.partialTranscript}\""
                    !snapshot.statusDetail.isNullOrBlank() -> snapshot.statusDetail
                    else -> "Say \"Hey Jarvis\" to begin"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Active response or transcript display
            AnimatedVisibility(
                visible = snapshot.lastResponseText.isNotBlank() && snapshot.pendingConfirmation == null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = SurfaceElevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (snapshot.lastHeardText.isNotBlank()) {
                            Text(
                                text = "You: \"${snapshot.lastHeardText}\"",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = snapshot.lastResponseText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("assistant_response_text"),
                        )
                    }
                }
            }

            // Active Call Confirmation / Duplicate Contact Disambiguation Card
            snapshot.pendingConfirmation?.let { pending ->
                Spacer(Modifier.height(14.dp))
                ConfirmationCard(
                    pending = pending,
                    onConfirmCall = onConfirmCall,
                    onSelectContact = onSelectContact,
                    onCancel = onCancelPending,
                )
            }

            Spacer(Modifier.height(20.dp))

            // Primary Override & Utility Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onToggleListening,
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 50.dp)
                        .testTag("toggle_listening_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListeningActive) SurfaceElevated else ArcCyan,
                        contentColor = if (isListeningActive) MaterialTheme.colorScheme.onSurface else AbyssVoid,
                    ),
                    border = if (isListeningActive) BorderStroke(1.dp, BorderCyanSubtle) else null,
                ) {
                    Icon(
                        imageVector = if (isListeningActive) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isListeningActive) {
                            stringResource(R.string.action_stop_listening)
                        } else {
                            stringResource(R.string.action_start_listening)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onToggleSleep,
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 50.dp)
                        .testTag("toggle_sleep_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Icon(
                        imageVector = if (snapshot.state == AssistantState.SLEEPING) {
                            Icons.Rounded.WbSunny
                        } else {
                            Icons.Rounded.Bedtime
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (snapshot.state == AssistantState.SLEEPING) {
                            stringResource(R.string.action_wake)
                        } else {
                            stringResource(R.string.action_sleep)
                        },
                        maxLines = 1,
                    )
                }

                Surface(
                    onClick = { showCommandDialog = true },
                    shape = MaterialTheme.shapes.large,
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("open_type_command_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = stringResource(R.string.action_type_command),
                            tint = ArcCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Compact Recent Commands Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = ArcCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.recent_commands),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                TextButton(
                    onClick = onViewAllHistory,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("view_all_history_button"),
                ) {
                    Text(stringResource(R.string.view_all))
                }
            }

            if (uiState.recentHistory.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = SurfaceElevated.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.no_commands_yet),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.no_commands_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.recentHistory.take(3).forEach { item ->
                        CompactHistoryRow(
                            item = item,
                            onClick = onViewAllHistory,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCommandDialog) {
        TypeCommandDialog(
            onDismiss = { showCommandDialog = false },
            onSubmit = { cmd ->
                showCommandDialog = false
                onSubmitTextCommand(cmd)
            },
        )
    }
}

@Composable
private fun CompactHistoryRow(
    item: CommandHistoryItem,
    onClick: () -> Unit,
) {
    val icon = categoryIcon(item.category)
    val timeStr = remember(item.timestamp) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(item.timestamp))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = SurfaceElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (item.succeeded) ArcCyan else ErrorCoral,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.rawText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.responseText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = timeStr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TypeCommandDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val samples = listOf(
        "Hey Jarvis",
        "What time is it?",
        "What's today's date?",
        "Open YouTube",
        "Call 0912345678",
        "Turn on flashlight",
        "ሰዓቱ ስንት ነው?",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightNavy,
        title = {
            Text(
                text = stringResource(R.string.action_type_command),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Try \"Hey Jarvis, what time is it?\"") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (input.isNotBlank()) onSubmit(input)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("typed_command_input"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    samples.forEach { sample ->
                        AssistChip(
                            onClick = { input = sample },
                            label = { Text(sample, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = SurfaceElevated,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (input.isNotBlank()) onSubmit(input) },
                enabled = input.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("send_typed_command_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.cd_send_command),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_send))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

internal fun categoryIcon(category: String): ImageVector {
    return when (runCatching { CommandCategory.valueOf(category) }.getOrDefault(CommandCategory.UNKNOWN)) {
        CommandCategory.WAKE -> Icons.Rounded.Mic
        CommandCategory.BASIC -> Icons.Rounded.Schedule
        CommandCategory.APP -> Icons.Rounded.OpenInNew
        CommandCategory.CALL -> Icons.Rounded.Call
        CommandCategory.DEVICE -> Icons.Rounded.FlashlightOn
        CommandCategory.SYSTEM -> Icons.Rounded.VolumeUp
        CommandCategory.UNKNOWN -> Icons.Rounded.History
    }
}

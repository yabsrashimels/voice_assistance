package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.presentation.JarvisViewModel
import com.example.presentation.screens.AssistantScreen
import com.example.presentation.screens.HistoryScreen
import com.example.presentation.screens.SettingsScreen
import com.example.ui.theme.AbyssVoid
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MistBlue

private enum class JarvisTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    ASSISTANT("assistant", R.string.nav_assistant, Icons.Rounded.Mic, Icons.Outlined.Mic, "nav_tab_assistant"),
    HISTORY("history", R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_tab_history"),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_tab_settings"),
}

class MainActivity : ComponentActivity() {

    private val viewModel: JarvisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(MidnightNavy.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(AbyssVoid.toArgb()),
        )
        setContent {
            JarvisTheme {
                JarvisApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppLaunchedOrResumed()
    }
}

@Composable
private fun JarvisApp(viewModel: JarvisViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(JarvisTab.ASSISTANT) }
    var showMicRationale by remember { mutableStateOf(false) }
    var hasAutoStarted by rememberSaveable { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.startAutoListeningIfAllowed()
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    LaunchedEffect(Unit) {
        if (!hasAutoStarted) {
            hasAutoStarted = true
            if (uiState.permissions.microphoneGranted) {
                viewModel.startAutoListeningIfAllowed()
            } else {
                showMicRationale = true
            }
        }
    }

    BackHandler(enabled = currentTab != JarvisTab.ASSISTANT) {
        currentTab = JarvisTab.ASSISTANT
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = AbyssVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MidnightNavy,
                        contentColor = ArcCyan,
                    ) {
                        JarvisTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AbyssVoid,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = ArcCyan,
                                    unselectedIconColor = MistBlue,
                                    unselectedTextColor = MistBlue,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MidnightNavy,
                        contentColor = ArcCyan,
                    ) {
                        JarvisTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = AbyssVoid,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = ArcCyan,
                                    unselectedIconColor = MistBlue,
                                    unselectedTextColor = MistBlue,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        JarvisTab.ASSISTANT -> AssistantScreen(
                            uiState = uiState,
                            onOrbClick = viewModel::onOrbTapped,
                            onToggleListening = viewModel::toggleListening,
                            onToggleSleep = viewModel::toggleSleep,
                            onSubmitTextCommand = viewModel::submitTextCommand,
                            onConfirmCall = viewModel::confirmPendingCall,
                            onSelectContact = viewModel::selectDisambiguatedContact,
                            onCancelPending = viewModel::cancelPendingAction,
                            onDismissNotice = viewModel::dismissNotice,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onViewAllHistory = { currentTab = JarvisTab.HISTORY },
                        )

                        JarvisTab.HISTORY -> HistoryScreen(
                            items = uiState.allHistory,
                            onDeleteItem = viewModel::deleteHistoryItem,
                            onClearAll = viewModel::clearHistory,
                        )

                        JarvisTab.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            onLanguageSelected = viewModel::updateLanguage,
                            onPitchChanged = viewModel::updateVoicePitch,
                            onRateChanged = viewModel::updateVoiceRate,
                            onVoiceSelected = viewModel::updateSelectedVoice,
                            onTestVoice = viewModel::testVoice,
                            onPreferOfflineChanged = viewModel::updatePreferOffline,
                            onAutoStartChanged = viewModel::updateAutoStart,
                            onBackgroundListeningChanged = viewModel::updateBackgroundListening,
                            onDirectCallChanged = viewModel::updateDirectCallEnabled,
                            onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onRequestContacts = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            onRequestCallPhone = { callPermissionLauncher.launch(Manifest.permission.CALL_PHONE) },
                            onRequestNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenVoiceInputSettings = viewModel::openVoiceInputSettings,
                            onOpenTtsSettings = viewModel::openTtsSettings,
                            onOpenAppSettings = viewModel::openAppSettings,
                        )
                    }
                }
            }
        }
    }

    if (showMicRationale) {
        AlertDialog(
            onDismissRequest = { showMicRationale = false },
            containerColor = MidnightNavy,
            title = {
                Text(
                    text = "Microphone Access",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = "JARVIS uses your microphone locally to detect \"Hey Jarvis\" and understand your voice commands. All command processing runs on-device without paid APIs or hidden audio uploads. You can pause or revoke microphone access anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showMicRationale = false
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.testTag("rationale_allow_mic_button"),
                ) {
                    Text("Allow Microphone", color = ArcCyan)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMicRationale = false },
                ) {
                    Text("Not Now", color = Color.Gray)
                }
            },
        )
    }
}

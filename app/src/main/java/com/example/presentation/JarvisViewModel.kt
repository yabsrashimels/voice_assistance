package com.example.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.JarvisApplication
import com.example.domain.AssistantSnapshot
import com.example.domain.CommandHistoryItem
import com.example.domain.JarvisLanguage
import com.example.domain.JarvisSettings
import com.example.domain.PermissionStatus
import com.example.domain.SpeechCapabilities
import com.example.domain.TtsStatus
import com.example.permissions.PermissionHelper
import com.example.services.JarvisListeningService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JarvisUiState(
    val snapshot: AssistantSnapshot = AssistantSnapshot(),
    val settings: JarvisSettings = JarvisSettings(),
    val recentHistory: List<CommandHistoryItem> = emptyList(),
    val allHistory: List<CommandHistoryItem> = emptyList(),
    val permissions: PermissionStatus = PermissionStatus(),
    val ttsStatus: TtsStatus = TtsStatus(),
    val speechCapabilities: SpeechCapabilities = SpeechCapabilities(),
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JarvisApplication
    private val controller = app.jarvisController
    private val settingsRepo = app.settingsRepository
    private val historyRepo = app.historyRepository

    private val _permissions = MutableStateFlow(PermissionHelper.checkStatus(application))

    val uiState: StateFlow<JarvisUiState> = combine(
        controller.snapshot,
        settingsRepo.settings,
        historyRepo.observeRecent(4),
        historyRepo.observeAll(),
        _permissions,
    ) { snapshot, settings, recent, all, perms ->
        JarvisUiState(
            snapshot = snapshot,
            settings = settings,
            recentHistory = recent,
            allHistory = all,
            permissions = perms,
            ttsStatus = controller.ttsStatus.value,
            speechCapabilities = controller.speechCapabilities.value,
        )
    }.combine(controller.ttsStatus) { state, tts ->
        state.copy(ttsStatus = tts)
    }.combine(controller.speechCapabilities) { state, speech ->
        state.copy(speechCapabilities = speech)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = JarvisUiState(
            snapshot = controller.snapshot.value,
            settings = settingsRepo.settings.value,
            permissions = _permissions.value,
            ttsStatus = controller.ttsStatus.value,
            speechCapabilities = controller.speechCapabilities.value,
        ),
    )

    fun onAppLaunchedOrResumed() {
        refreshPermissions()
        controller.refreshCapabilitiesAndVoices()
    }

    fun startAutoListeningIfAllowed() {
        refreshPermissions()
        controller.initializeAndAutoStart()
        if (settingsRepo.settings.value.backgroundListeningEnabled &&
            _permissions.value.microphoneGranted
        ) {
            JarvisListeningService.start(app)
        }
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.checkStatus(app)
    }

    fun toggleListening() {
        val current = controller.snapshot.value
        val active = current.state != com.example.domain.AssistantState.PAUSED &&
            current.state != com.example.domain.AssistantState.ERROR
        if (active) {
            if (current.isBackgroundServiceRunning) {
                JarvisListeningService.stop(app)
            } else {
                controller.stopListening(fromUser = true)
            }
        } else {
            if (settingsRepo.settings.value.backgroundListeningEnabled) {
                JarvisListeningService.start(app)
            } else {
                controller.startListening(fromUser = true)
            }
        }
    }

    fun toggleSleep() {
        val state = controller.snapshot.value.state
        if (state == com.example.domain.AssistantState.SLEEPING) {
            controller.wakeManually()
        } else {
            controller.sleep()
        }
    }

    fun onOrbTapped() {
        val snap = controller.snapshot.value
        when (snap.state) {
            com.example.domain.AssistantState.PAUSED,
            com.example.domain.AssistantState.ERROR,
            -> controller.startListening(fromUser = true)
            com.example.domain.AssistantState.SLEEPING,
            com.example.domain.AssistantState.LISTENING_FOR_WAKE,
            -> controller.wakeManually()
            else -> Unit
        }
    }

    fun submitTextCommand(text: String) {
        controller.submitTextCommand(text)
    }

    fun confirmPendingCall() {
        controller.confirmPendingCall()
    }

    fun selectDisambiguatedContact(index: Int) {
        controller.selectDisambiguatedContact(index)
    }

    fun cancelPendingAction() {
        controller.cancelPendingAction()
    }

    fun dismissNotice() {
        controller.dismissNotice()
    }

    fun updateLanguage(language: JarvisLanguage) {
        settingsRepo.updateLanguage(language)
    }

    fun updateVoicePitch(pitch: Float) {
        settingsRepo.updateVoicePitch(pitch)
    }

    fun updateVoiceRate(rate: Float) {
        settingsRepo.updateVoiceRate(rate)
    }

    fun updateSelectedVoice(voiceName: String?) {
        settingsRepo.updateSelectedVoiceName(voiceName)
    }

    fun updatePreferOffline(preferOffline: Boolean) {
        settingsRepo.updatePreferOffline(preferOffline)
    }

    fun updateAutoStart(enabled: Boolean) {
        settingsRepo.updateAutoStartListening(enabled)
    }

    fun updateBackgroundListening(enabled: Boolean) {
        settingsRepo.updateBackgroundListening(enabled)
        if (enabled && _permissions.value.microphoneGranted) {
            JarvisListeningService.start(app)
        } else if (!enabled && controller.snapshot.value.isBackgroundServiceRunning) {
            JarvisListeningService.stop(app)
        }
    }

    fun updateDirectCallEnabled(enabled: Boolean) {
        settingsRepo.updateDirectCallEnabled(enabled)
    }

    fun testVoice() {
        controller.testVoice()
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { historyRepo.deleteById(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyRepo.clearAll() }
    }

    fun openAppSettings() = PermissionHelper.openAppSettings(app)
    fun openVoiceInputSettings() = PermissionHelper.openVoiceInputSettings(app)
    fun openTtsSettings() = PermissionHelper.openTtsSettings(app)
}

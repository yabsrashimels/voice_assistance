package com.example.services

import android.Manifest
import android.content.Context
import com.example.data.CommandHistoryRepository
import com.example.data.SettingsRepository
import com.example.domain.AssistantSnapshot
import com.example.domain.AssistantState
import com.example.domain.CommandCategory
import com.example.domain.CommandExecutor
import com.example.domain.CommandParser
import com.example.domain.DetectedLanguage
import com.example.domain.ExecutionResult
import com.example.domain.JarvisLanguage
import com.example.domain.JarvisResponder
import com.example.domain.PendingConfirmation
import com.example.domain.SpeechCapabilities
import com.example.domain.TtsStatus
import com.example.domain.WakeWordDetector
import com.example.permissions.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Central state-machine orchestrator linking SpeechRecognizer, WakeWordDetector,
 * CommandParser, CommandExecutor, TextToSpeech, and local Room history.
 */
class JarvisController(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: CommandHistoryRepository,
    private val commandExecutor: CommandExecutor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _snapshot = MutableStateFlow(AssistantSnapshot(state = AssistantState.INITIALIZING))
    val snapshot: StateFlow<AssistantSnapshot> = _snapshot.asStateFlow()

    private val speechManager = SpeechRecognizerManager(
        context = context,
        onPartialResult = ::handlePartialTranscript,
        onFinalResult = ::handleFinalTranscript,
        onRmsChanged = { rms -> _snapshot.update { it.copy(audioLevelRms = rms) } },
        onErrorNotice = ::handleSpeechError,
    )

    private val ttsManager = TextToSpeechManager(
        context = context,
        onSpeakingStateChanged = ::handleSpeakingChanged,
    )

    val ttsStatus: StateFlow<TtsStatus> = ttsManager.status
    val speechCapabilities: StateFlow<SpeechCapabilities> = speechManager.capabilities

    private var commandTimeoutJob: Job? = null
    private var resumeListenJob: Job? = null
    private var wakeHandledFromPartial = false
    private var lastPartialWakeTimestamp = 0L
    private var initialized = false

    init {
        scope.launch {
            settingsRepository.settings.collect { settings ->
                ttsManager.applySettings(
                    pitch = settings.voicePitch,
                    rate = settings.voiceRate,
                    voiceName = settings.selectedVoiceName,
                )
                if (initialized && !_snapshot.value.isManuallyStopped) {
                    speechManager.updateSessionParameters(
                        localeTag = settings.language.localeTag,
                        preferOffline = settings.preferOfflineRecognition,
                        idleBackoffMs = currentBackoffMs(),
                    )
                }
            }
        }
    }

    fun initializeAndAutoStart() {
        speechManager.refreshCapabilities()
        ttsManager.refreshVoiceCatalog()
        initialized = true

        val settings = settingsRepository.settings.value
        val hasMic = PermissionHelper.isGranted(context, Manifest.permission.RECORD_AUDIO)
        if (!hasMic) {
            _snapshot.update {
                it.copy(
                    state = AssistantState.PAUSED,
                    statusDetail = "Grant microphone access to enable hands-free listening.",
                    noticeBanner = "Microphone permission is needed to detect \"Hey Jarvis\".",
                )
            }
            return
        }

        if (settings.autoStartListening && !_snapshot.value.isManuallyStopped) {
            startListening(fromUser = false)
        } else {
            _snapshot.update {
                it.copy(
                    state = AssistantState.PAUSED,
                    statusDetail = "Listening paused. Tap Start Listening to begin.",
                )
            }
        }
    }

    fun startListening(fromUser: Boolean = true) {
        if (!PermissionHelper.isGranted(context, Manifest.permission.RECORD_AUDIO)) {
            _snapshot.update {
                it.copy(
                    state = AssistantState.PAUSED,
                    statusDetail = "Microphone permission required.",
                    noticeBanner = "Please grant Microphone permission so JARVIS can listen.",
                )
            }
            return
        }

        if (fromUser) {
            _snapshot.update { it.copy(isManuallyStopped = false, noticeBanner = null) }
        }
        wakeHandledFromPartial = false

        val targetState = if (_snapshot.value.pendingConfirmation != null) {
            AssistantState.AWAITING_CONFIRMATION
        } else {
            AssistantState.LISTENING_FOR_WAKE
        }
        _snapshot.update {
            it.copy(
                state = targetState,
                statusDetail = if (targetState == AssistantState.AWAITING_CONFIRMATION) {
                    "Say Yes to confirm or No to cancel."
                } else {
                    "Say \"Hey Jarvis\" anytime."
                },
                partialTranscript = "",
                noticeBanner = null,
            )
        }
        startRecognizerForCurrentState()
    }

    fun stopListening(fromUser: Boolean = true) {
        commandTimeoutJob?.cancel()
        resumeListenJob?.cancel()
        speechManager.pauseListening()
        if (fromUser) {
            ttsManager.stop()
        }
        _snapshot.update {
            it.copy(
                state = AssistantState.PAUSED,
                statusDetail = "Manual override active — microphone released.",
                partialTranscript = "",
                audioLevelRms = 0f,
                pendingConfirmation = null,
                isManuallyStopped = fromUser,
            )
        }
    }

    fun sleep() {
        commandTimeoutJob?.cancel()
        resumeListenJob?.cancel()
        _snapshot.update {
            it.copy(
                state = AssistantState.SLEEPING,
                statusDetail = "Low-power standby. Say \"Hey Jarvis\" to wake.",
                pendingConfirmation = null,
                partialTranscript = "",
            )
        }
        if (PermissionHelper.isGranted(context, Manifest.permission.RECORD_AUDIO) && !_snapshot.value.isManuallyStopped) {
            startRecognizerForCurrentState()
        }
    }

    fun wakeManually() {
        if (!PermissionHelper.isGranted(context, Manifest.permission.RECORD_AUDIO)) {
            _snapshot.update {
                it.copy(noticeBanner = "Grant Microphone permission or type a command below.")
            }
            return
        }
        _snapshot.update { it.copy(isManuallyStopped = false) }
        triggerWakeResponse(preferredLangForCurrentMode())
    }

    fun submitTextCommand(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        commandTimeoutJob?.cancel()
        resumeListenJob?.cancel()
        speechManager.pauseListening()

        val currentPending = _snapshot.value.pendingConfirmation
        val settings = settingsRepository.settings.value

        // Allow testing full "Hey Jarvis, ..." flow via text as well
        val wakeResult = WakeWordDetector.detect(text, settings.language)
        if (wakeResult.detected && currentPending == null) {
            if (wakeResult.trailingCommand.isBlank()) {
                _snapshot.update {
                    it.copy(
                        lastHeardText = text,
                        activeLanguage = wakeResult.language,
                    )
                }
                triggerWakeResponse(wakeResult.language)
                return
            } else {
                processCommand(wakeResult.trailingCommand, fullTranscript = text, wakeLang = wakeResult.language)
                return
            }
        }

        processCommand(text, fullTranscript = text, wakeLang = null)
    }

    fun confirmPendingCall() {
        if (_snapshot.value.pendingConfirmation !is PendingConfirmation.ConfirmCall) return
        commandTimeoutJob?.cancel()
        speechManager.pauseListening()
        val lang = _snapshot.value.pendingConfirmation?.language ?: DetectedLanguage.ENGLISH
        val yesText = if (lang == DetectedLanguage.AMHARIC) "አዎ" else "Yes"
        processCommand(yesText, fullTranscript = yesText, wakeLang = lang)
    }

    fun selectDisambiguatedContact(index: Int) {
        val pending = _snapshot.value.pendingConfirmation as? PendingConfirmation.DisambiguateContacts ?: return
        val contact = pending.matches.getOrNull(index) ?: return
        commandTimeoutJob?.cancel()
        speechManager.pauseListening()
        val result = commandExecutor.execute(
            intent = com.example.domain.CommandIntent.SelectOption(
                index = index,
                label = contact.displayName,
                language = pending.language,
            ),
            pendingConfirmation = pending,
            directCallPreference = settingsRepository.settings.value.directCallEnabled,
        )
        applyExecutionResult(rawText = contact.displayName, result = result)
    }

    fun cancelPendingAction() {
        if (_snapshot.value.pendingConfirmation == null) return
        commandTimeoutJob?.cancel()
        speechManager.pauseListening()
        val lang = _snapshot.value.pendingConfirmation?.language ?: DetectedLanguage.ENGLISH
        val noText = if (lang == DetectedLanguage.AMHARIC) "አይ" else "No"
        processCommand(noText, fullTranscript = noText, wakeLang = lang)
    }

    fun testVoice() {
        val settings = settingsRepository.settings.value
        val lang = if (settings.language == JarvisLanguage.AMHARIC) {
            DetectedLanguage.AMHARIC
        } else {
            DetectedLanguage.ENGLISH
        }
        val sample = if (lang == DetectedLanguage.AMHARIC) {
            "ሰላም፣ እኔ ጃርቪስ ነኝ። በምን ልርዳዎት?"
        } else {
            "Hello! I am Jarvis, your personal voice assistant. What can I help you with?"
        }
        speakThenResume(sample, lang, targetAfterSpeech = _snapshot.value.state)
    }

    fun dismissNotice() {
        _snapshot.update { it.copy(noticeBanner = null) }
    }

    fun setBackgroundServiceRunning(running: Boolean) {
        _snapshot.update { it.copy(isBackgroundServiceRunning = running) }
    }

    fun reportServiceLimitation(message: String) {
        _snapshot.update { it.copy(noticeBanner = message) }
    }

    fun refreshCapabilitiesAndVoices() {
        speechManager.refreshCapabilities()
        ttsManager.refreshVoiceCatalog()
    }

    fun shutdown() {
        commandTimeoutJob?.cancel()
        resumeListenJob?.cancel()
        speechManager.destroy()
        ttsManager.shutdown()
    }

    private fun handlePartialTranscript(partial: String) {
        val state = _snapshot.value.state
        _snapshot.update { it.copy(partialTranscript = partial) }

        if (state == AssistantState.LISTENING_FOR_WAKE || state == AssistantState.SLEEPING) {
            val now = System.currentTimeMillis()
            if (now - lastPartialWakeTimestamp < 1600L) return
            val wake = WakeWordDetector.detect(partial, settingsRepository.settings.value.language)
            if (wake.detected && wake.trailingCommand.isBlank()) {
                // Only interrupt immediately on exact "hey jarvis" / "hello jarvis" / Amharic equivalents
                val phraseWords = wake.wakePhrase.split(" ").size
                if (phraseWords >= 2 || wake.language == DetectedLanguage.AMHARIC) {
                    wakeHandledFromPartial = true
                    lastPartialWakeTimestamp = now
                    _snapshot.update {
                        it.copy(
                            lastHeardText = partial,
                            activeLanguage = wake.language,
                        )
                    }
                    triggerWakeResponse(wake.language)
                }
            }
        }
    }

    private fun handleFinalTranscript(primary: String, alternatives: List<String>) {
        if (wakeHandledFromPartial) {
            wakeHandledFromPartial = false
            return
        }

        val state = _snapshot.value.state
        val settings = settingsRepository.settings.value

        _snapshot.update {
            it.copy(
                partialTranscript = "",
                lastHeardText = primary,
            )
        }

        when (state) {
            AssistantState.LISTENING_FOR_WAKE,
            AssistantState.SLEEPING,
            -> {
                val wakeResult = alternatives
                    .asSequence()
                    .map { WakeWordDetector.detect(it, settings.language) }
                    .firstOrNull { it.detected }
                    ?: WakeWordDetector.detect(primary, settings.language)

                if (wakeResult.detected) {
                    _snapshot.update { it.copy(activeLanguage = wakeResult.language) }
                    if (wakeResult.trailingCommand.isNotBlank()) {
                        processCommand(
                            commandText = wakeResult.trailingCommand,
                            fullTranscript = primary,
                            wakeLang = wakeResult.language,
                        )
                    } else {
                        triggerWakeResponse(wakeResult.language)
                    }
                }
            }

            AssistantState.AWAITING_COMMAND,
            AssistantState.AWAITING_CONFIRMATION,
            -> {
                processCommand(commandText = primary, fullTranscript = primary, wakeLang = null)
            }

            else -> Unit
        }
    }

    private fun triggerWakeResponse(lang: DetectedLanguage) {
        commandTimeoutJob?.cancel()
        resumeListenJob?.cancel()
        speechManager.pauseListening()

        val greeting = JarvisResponder.wakeGreeting(lang)
        _snapshot.update {
            it.copy(
                state = AssistantState.WAKE_DETECTED,
                statusDetail = "Wake word detected...",
                lastResponseText = greeting,
                activeLanguage = lang,
                partialTranscript = "",
                pendingConfirmation = null,
            )
        }

        scope.launch {
            historyRepository.record(
                rawText = _snapshot.value.lastHeardText.ifBlank { "Hey Jarvis" },
                commandLabel = "Wake Word",
                responseText = greeting,
                category = CommandCategory.WAKE.name,
                languageCode = lang.code,
                succeeded = true,
            )
        }

        speakThenResume(
            text = greeting,
            language = lang,
            targetAfterSpeech = AssistantState.AWAITING_COMMAND,
            startCommandTimeout = true,
        )
    }

    private fun processCommand(
        commandText: String,
        fullTranscript: String,
        wakeLang: DetectedLanguage?,
    ) {
        commandTimeoutJob?.cancel()
        speechManager.pauseListening()

        val settings = settingsRepository.settings.value
        val currentPending = _snapshot.value.pendingConfirmation

        _snapshot.update {
            it.copy(
                state = AssistantState.PROCESSING,
                statusDetail = "Processing command...",
                lastHeardText = fullTranscript,
                partialTranscript = "",
            )
        }

        val intent = CommandParser.parse(
            rawText = commandText,
            preferredLanguage = if (wakeLang == DetectedLanguage.AMHARIC) JarvisLanguage.AMHARIC else settings.language,
            awaitingConfirmation = currentPending is PendingConfirmation.ConfirmCall,
            awaitingDisambiguation = currentPending is PendingConfirmation.DisambiguateContacts,
        )

        val result = commandExecutor.execute(
            intent = intent,
            pendingConfirmation = currentPending,
            directCallPreference = settings.directCallEnabled,
        )

        applyExecutionResult(rawText = fullTranscript, result = result)
    }

    private fun applyExecutionResult(rawText: String, result: ExecutionResult) {
        val nextState = result.nextState ?: AssistantState.LISTENING_FOR_WAKE

        // Track flashlight toggle state visually
        val updatedFlashlight = when (result.commandLabel) {
            "Flashlight On" -> if (result.succeeded) true else _snapshot.value.isFlashlightOn
            "Flashlight Off" -> if (result.succeeded) false else _snapshot.value.isFlashlightOn
            else -> _snapshot.value.isFlashlightOn
        }

        _snapshot.update {
            it.copy(
                lastResponseText = result.displayText,
                activeLanguage = result.language,
                pendingConfirmation = result.pendingConfirmation,
                isFlashlightOn = updatedFlashlight,
                isManuallyStopped = nextState == AssistantState.PAUSED,
                statusDetail = result.commandLabel,
            )
        }

        scope.launch {
            historyRepository.record(
                rawText = rawText,
                commandLabel = result.commandLabel,
                responseText = result.displayText,
                category = result.category.name,
                languageCode = result.language.code,
                succeeded = result.succeeded,
            )
        }

        speakThenResume(
            text = result.speechText,
            language = result.language,
            targetAfterSpeech = nextState,
            startCommandTimeout = nextState == AssistantState.AWAITING_CONFIRMATION,
        )
    }

    private fun speakThenResume(
        text: String,
        language: DetectedLanguage,
        targetAfterSpeech: AssistantState,
        startCommandTimeout: Boolean = false,
    ) {
        resumeListenJob?.cancel()
        speechManager.pauseListening()

        _snapshot.update {
            it.copy(
                state = AssistantState.SPEAKING,
                statusDetail = "Speaking...",
            )
        }

        ttsManager.speak(text, language) {
            resumeListenJob = scope.launch {
                // Brief acoustic settle delay avoids self-triggering on speaker echo
                delay(300L)
                if (targetAfterSpeech == AssistantState.PAUSED) {
                    _snapshot.update {
                        it.copy(
                            state = AssistantState.PAUSED,
                            statusDetail = "Listening stopped.",
                        )
                    }
                    return@launch
                }

                _snapshot.update {
                    it.copy(
                        state = targetAfterSpeech,
                        statusDetail = when (targetAfterSpeech) {
                            AssistantState.AWAITING_COMMAND -> "Listening for command..."
                            AssistantState.AWAITING_CONFIRMATION -> "Say Yes to confirm or No to cancel."
                            AssistantState.SLEEPING -> "Low-power standby. Say \"Hey Jarvis\" to wake."
                            else -> "Say \"Hey Jarvis\" anytime."
                        },
                    )
                }

                if (PermissionHelper.isGranted(context, Manifest.permission.RECORD_AUDIO) && !_snapshot.value.isManuallyStopped) {
                    startRecognizerForCurrentState()
                }

                if (startCommandTimeout) {
                    scheduleCommandTimeout()
                }
            }
        }
    }

    private fun scheduleCommandTimeout() {
        commandTimeoutJob?.cancel()
        commandTimeoutJob = scope.launch {
            delay(14_000L)
            val current = _snapshot.value.state
            if (current == AssistantState.AWAITING_COMMAND || current == AssistantState.AWAITING_CONFIRMATION) {
                _snapshot.update {
                    it.copy(
                        state = AssistantState.LISTENING_FOR_WAKE,
                        pendingConfirmation = null,
                        statusDetail = "Returned to wake-word standby.",
                    )
                }
                startRecognizerForCurrentState()
            }
        }
    }

    private fun handleSpeakingChanged(speaking: Boolean) {
        if (speaking) {
            _snapshot.update { it.copy(state = AssistantState.SPEAKING, statusDetail = "Speaking...") }
        }
    }

    private fun handleSpeechError(code: Int, message: String, fatal: Boolean) {
        _snapshot.update {
            it.copy(
                state = if (fatal) AssistantState.ERROR else it.state,
                statusDetail = if (fatal) message else it.statusDetail,
                noticeBanner = message,
            )
        }
    }

    private fun startRecognizerForCurrentState() {
        val settings = settingsRepository.settings.value
        speechManager.startListening(
            localeTag = settings.language.localeTag,
            preferOffline = settings.preferOfflineRecognition,
            idleBackoffMs = currentBackoffMs(),
        )
    }

    private fun currentBackoffMs(): Long {
        return when (_snapshot.value.state) {
            AssistantState.AWAITING_COMMAND,
            AssistantState.AWAITING_CONFIRMATION,
            -> 320L
            AssistantState.SLEEPING -> 2200L
            else -> 850L
        }
    }

    private fun preferredLangForCurrentMode(): DetectedLanguage {
        return if (settingsRepository.settings.value.language == JarvisLanguage.AMHARIC) {
            DetectedLanguage.AMHARIC
        } else {
            DetectedLanguage.ENGLISH
        }
    }
}

package com.example.domain

enum class AssistantState {
    INITIALIZING,
    LISTENING_FOR_WAKE,
    WAKE_DETECTED,
    AWAITING_COMMAND,
    PROCESSING,
    AWAITING_CONFIRMATION,
    SPEAKING,
    SLEEPING,
    PAUSED,
    ERROR,
}

enum class JarvisLanguage(val code: String, val localeTag: String, val label: String) {
    AUTO("auto", "en-US", "Auto (EN / AM)"),
    ENGLISH("en", "en-US", "English"),
    AMHARIC("am", "am-ET", "አማርኛ (Amharic)"),
}

enum class DetectedLanguage(val code: String, val localeTag: String) {
    ENGLISH("en", "en-US"),
    AMHARIC("am", "am-ET"),
}

enum class CommandCategory {
    WAKE,
    BASIC,
    APP,
    CALL,
    DEVICE,
    SYSTEM,
    UNKNOWN,
}

enum class SupportedApp(
    val displayName: String,
    val amharicName: String,
    val candidatePackages: List<String>,
) {
    YOUTUBE(
        displayName = "YouTube",
        amharicName = "ዩቲዩብ",
        candidatePackages = listOf("com.google.android.youtube"),
    ),
    WHATSAPP(
        displayName = "WhatsApp",
        amharicName = "ዋትስአፕ",
        candidatePackages = listOf("com.whatsapp", "com.whatsapp.w4b"),
    ),
    FACEBOOK(
        displayName = "Facebook",
        amharicName = "ፌስቡክ",
        candidatePackages = listOf("com.facebook.katana", "com.facebook.lite"),
    ),
    SETTINGS(
        displayName = "Settings",
        amharicName = "ሴቲንግስ",
        candidatePackages = listOf("com.android.settings"),
    ),
    CHROME(
        displayName = "Chrome",
        amharicName = "ክሮም",
        candidatePackages = listOf("com.android.chrome"),
    ),
    CALCULATOR(
        displayName = "Calculator",
        amharicName = "ካልኩሌተር",
        candidatePackages = listOf(
            "com.google.android.calculator",
            "com.android.calculator2",
            "com.sec.android.app.popupcalculator",
            "com.miui.calculator",
        ),
    ),
}

sealed interface CommandIntent {
    val language: DetectedLanguage

    data class TimeQuery(override val language: DetectedLanguage) : CommandIntent
    data class DateQuery(override val language: DetectedLanguage) : CommandIntent
    data class Hello(override val language: DetectedLanguage) : CommandIntent
    data class HowAreYou(override val language: DetectedLanguage) : CommandIntent
    data class ThankYou(override val language: DetectedLanguage) : CommandIntent
    data class GoodMorning(override val language: DetectedLanguage) : CommandIntent
    data class GoodNight(override val language: DetectedLanguage) : CommandIntent
    data class OpenApp(val app: SupportedApp, override val language: DetectedLanguage) : CommandIntent
    data class CallContact(val queryName: String, override val language: DetectedLanguage) : CommandIntent
    data class CallNumber(val rawNumber: String, override val language: DetectedLanguage) : CommandIntent
    data class Flashlight(val turnOn: Boolean, override val language: DetectedLanguage) : CommandIntent
    data class VolumeChange(val increase: Boolean, override val language: DetectedLanguage) : CommandIntent
    data class StopListening(override val language: DetectedLanguage) : CommandIntent
    data class Sleep(override val language: DetectedLanguage) : CommandIntent
    data class ConfirmYes(override val language: DetectedLanguage) : CommandIntent
    data class ConfirmNo(override val language: DetectedLanguage) : CommandIntent
    data class SelectOption(val index: Int?, val label: String, override val language: DetectedLanguage) : CommandIntent
    data class Unknown(val rawText: String, override val language: DetectedLanguage) : CommandIntent
}

data class ContactMatch(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val numberTypeLabel: String,
    val carrierHint: String? = null,
)

sealed interface PendingConfirmation {
    val language: DetectedLanguage

    data class ConfirmCall(
        val displayName: String?,
        val phoneNumber: String,
        val displayFormattedNumber: String,
        val carrierHint: String? = null,
        val useDirectCall: Boolean,
        override val language: DetectedLanguage,
    ) : PendingConfirmation

    data class DisambiguateContacts(
        val queryName: String,
        val matches: List<ContactMatch>,
        override val language: DetectedLanguage,
    ) : PendingConfirmation
}

data class ExecutionResult(
    val speechText: String,
    val displayText: String,
    val commandLabel: String,
    val category: CommandCategory,
    val succeeded: Boolean,
    val language: DetectedLanguage,
    val nextState: AssistantState? = null,
    val pendingConfirmation: PendingConfirmation? = null,
)

data class WakeDetectionResult(
    val detected: Boolean,
    val wakePhrase: String = "",
    val trailingCommand: String = "",
    val language: DetectedLanguage = DetectedLanguage.ENGLISH,
)

data class JarvisSettings(
    val language: JarvisLanguage = JarvisLanguage.AUTO,
    val voicePitch: Float = 1.08f,
    val voiceRate: Float = 1.0f,
    val selectedVoiceName: String? = null,
    val preferOfflineRecognition: Boolean = true,
    val backgroundListeningEnabled: Boolean = false,
    val directCallEnabled: Boolean = false,
    val autoStartListening: Boolean = true,
)

data class VoiceInfo(
    val name: String,
    val localeTag: String,
    val displayName: String,
    val isFemaleLikely: Boolean,
    val isNetworkRequired: Boolean,
)

data class TtsStatus(
    val initialized: Boolean = false,
    val activeVoiceName: String = "",
    val activeVoiceLocale: String = "",
    val isAmharicAvailable: Boolean = false,
    val availableVoices: List<VoiceInfo> = emptyList(),
    val fallbackMessage: String? = null,
)

data class SpeechCapabilities(
    val isRecognitionAvailable: Boolean = false,
    val isOnDeviceAvailable: Boolean = false,
    val activeRecognizerLabel: String = "System Default",
    val limitationMessage: String? = null,
)

data class PermissionStatus(
    val microphoneGranted: Boolean = false,
    val contactsGranted: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
)

data class CommandHistoryItem(
    val id: Long = 0,
    val rawText: String,
    val commandLabel: String,
    val responseText: String,
    val category: String,
    val languageCode: String,
    val timestamp: Long,
    val succeeded: Boolean,
)

data class AssistantSnapshot(
    val state: AssistantState = AssistantState.INITIALIZING,
    val statusDetail: String? = null,
    val partialTranscript: String = "",
    val lastHeardText: String = "",
    val lastResponseText: String = "",
    val activeLanguage: DetectedLanguage = DetectedLanguage.ENGLISH,
    val audioLevelRms: Float = 0f,
    val isBackgroundServiceRunning: Boolean = false,
    val isFlashlightOn: Boolean = false,
    val pendingConfirmation: PendingConfirmation? = null,
    val noticeBanner: String? = null,
    val isManuallyStopped: Boolean = false,
)

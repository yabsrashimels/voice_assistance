package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.JarvisLanguage
import com.example.domain.JarvisSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    private fun loadSettings(): JarvisSettings {
        val langCode = prefs.getString(KEY_LANGUAGE, JarvisLanguage.AUTO.code)
        val language = JarvisLanguage.entries.firstOrNull { it.code == langCode } ?: JarvisLanguage.AUTO
        return JarvisSettings(
            language = language,
            voicePitch = prefs.getFloat(KEY_VOICE_PITCH, 1.08f).coerceIn(0.75f, 1.45f),
            voiceRate = prefs.getFloat(KEY_VOICE_RATE, 1.0f).coerceIn(0.7f, 1.45f),
            selectedVoiceName = prefs.getString(KEY_VOICE_NAME, null)?.takeIf { it.isNotBlank() },
            preferOfflineRecognition = prefs.getBoolean(KEY_PREFER_OFFLINE, true),
            backgroundListeningEnabled = prefs.getBoolean(KEY_BACKGROUND_LISTENING, false),
            directCallEnabled = prefs.getBoolean(KEY_DIRECT_CALL, false),
            autoStartListening = prefs.getBoolean(KEY_AUTO_START, true),
        )
    }

    fun updateLanguage(language: JarvisLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _settings.value = _settings.value.copy(language = language)
    }

    fun updateVoicePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.45f)
        prefs.edit().putFloat(KEY_VOICE_PITCH, clamped).apply()
        _settings.value = _settings.value.copy(voicePitch = clamped)
    }

    fun updateVoiceRate(rate: Float) {
        val clamped = rate.coerceIn(0.7f, 1.45f)
        prefs.edit().putFloat(KEY_VOICE_RATE, clamped).apply()
        _settings.value = _settings.value.copy(voiceRate = clamped)
    }

    fun updateSelectedVoiceName(voiceName: String?) {
        prefs.edit().putString(KEY_VOICE_NAME, voiceName).apply()
        _settings.value = _settings.value.copy(selectedVoiceName = voiceName)
    }

    fun updatePreferOffline(preferOffline: Boolean) {
        prefs.edit().putBoolean(KEY_PREFER_OFFLINE, preferOffline).apply()
        _settings.value = _settings.value.copy(preferOfflineRecognition = preferOffline)
    }

    fun updateBackgroundListening(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_LISTENING, enabled).apply()
        _settings.value = _settings.value.copy(backgroundListeningEnabled = enabled)
    }

    fun updateDirectCallEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DIRECT_CALL, enabled).apply()
        _settings.value = _settings.value.copy(directCallEnabled = enabled)
    }

    fun updateAutoStartListening(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START, enabled).apply()
        _settings.value = _settings.value.copy(autoStartListening = enabled)
    }

    companion object {
        private const val PREFS_NAME = "jarvis_settings_prefs"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_VOICE_PITCH = "voice_pitch"
        private const val KEY_VOICE_RATE = "voice_rate"
        private const val KEY_VOICE_NAME = "voice_name"
        private const val KEY_PREFER_OFFLINE = "prefer_offline"
        private const val KEY_BACKGROUND_LISTENING = "background_listening"
        private const val KEY_DIRECT_CALL = "direct_call"
        private const val KEY_AUTO_START = "auto_start"
    }
}

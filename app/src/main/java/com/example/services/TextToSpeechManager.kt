package com.example.services

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.domain.DetectedLanguage
import com.example.domain.TtsStatus
import com.example.domain.VoiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class TextToSpeechManager(
    context: Context,
    private val onSpeakingStateChanged: (Boolean) -> Unit = {},
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var ready = false
    private var preferredVoiceName: String? = null
    private var pitch = 1.08f
    private var rate = 1.0f

    private var activeCallbacks = mutableMapOf<String, () -> Unit>()

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    override fun onInit(initStatus: Int) {
        if (initStatus != TextToSpeech.SUCCESS) {
            ready = false
            _status.value = TtsStatus(
                initialized = false,
                fallbackMessage = "Text-to-speech engine failed to initialize on this device.",
            )
            return
        }

        ready = true
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { onSpeakingStateChanged(true) }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    onSpeakingStateChanged(false)
                    utteranceId?.let { id -> activeCallbacks.remove(id)?.invoke() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    onSpeakingStateChanged(false)
                    utteranceId?.let { id -> activeCallbacks.remove(id)?.invoke() }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    onSpeakingStateChanged(false)
                    utteranceId?.let { id -> activeCallbacks.remove(id)?.invoke() }
                }
            }
        })

        applySettings(pitch, rate, preferredVoiceName)
        refreshVoiceCatalog()
    }

    fun applySettings(pitch: Float, rate: Float, voiceName: String?) {
        this.pitch = pitch.coerceIn(0.75f, 1.45f)
        this.rate = rate.coerceIn(0.7f, 1.45f)
        this.preferredVoiceName = voiceName

        val engine = tts ?: return
        if (!ready) return

        engine.setPitch(this.pitch)
        engine.setSpeechRate(this.rate)

        val chosen = resolveEnglishFemaleVoice(engine, voiceName)
        if (chosen != null) {
            runCatching { engine.voice = chosen }
        } else {
            runCatching { engine.language = Locale.US }
        }
        refreshVoiceCatalog()
    }

    fun speak(
        text: String,
        language: DetectedLanguage,
        onComplete: () -> Unit = {},
    ) {
        val engine = tts
        if (!ready || engine == null || text.isBlank()) {
            mainHandler.post { onComplete() }
            return
        }

        mainHandler.post {
            val utteranceId = UUID.randomUUID().toString()
            activeCallbacks[utteranceId] = onComplete

            var spokenText = text
            if (language == DetectedLanguage.AMHARIC) {
                val amharicVoice = findAmharicVoice(engine)
                if (amharicVoice != null) {
                    runCatching { engine.voice = amharicVoice }
                } else {
                    // Graceful fallback when device lacks Amharic TTS voice data
                    val englishVoice = resolveEnglishFemaleVoice(engine, preferredVoiceName)
                    if (englishVoice != null) {
                        runCatching { engine.voice = englishVoice }
                    } else {
                        runCatching { engine.language = Locale.US }
                    }
                    spokenText = "Amharic voice output is not installed on this device. Please see the response on screen."
                }
            } else {
                val englishVoice = resolveEnglishFemaleVoice(engine, preferredVoiceName)
                if (englishVoice != null) {
                    runCatching { engine.voice = englishVoice }
                } else {
                    runCatching { engine.language = Locale.US }
                }
            }

            engine.setPitch(pitch)
            engine.setSpeechRate(rate)
            val result = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                activeCallbacks.remove(utteranceId)?.invoke()
                onSpeakingStateChanged(false)
            }
        }
    }

    fun stop() {
        mainHandler.post {
            activeCallbacks.clear()
            runCatching { tts?.stop() }
            onSpeakingStateChanged(false)
        }
    }

    fun shutdown() {
        mainHandler.post {
            activeCallbacks.clear()
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
        }
    }

    fun refreshVoiceCatalog() {
        val engine = tts ?: return
        if (!ready) return

        val voices = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        val isAmharicReady = findAmharicVoice(engine) != null ||
            runCatching {
                val res = engine.isLanguageAvailable(Locale.forLanguageTag("am-ET"))
                res >= TextToSpeech.LANG_AVAILABLE
            }.getOrDefault(false)

        val mapped = voices
            .filter { voice ->
                val lang = voice.locale.language.lowercase()
                lang == "en" || lang == "am"
            }
            .sortedWith(
                compareByDescending<Voice> { it.locale.language.lowercase() == "am" }
                    .thenByDescending { isLikelyFemale(it) }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenBy { it.locale.toLanguageTag() }
                    .thenBy { it.name },
            )
            .take(24)
            .map { voice ->
                VoiceInfo(
                    name = voice.name,
                    localeTag = voice.locale.toLanguageTag(),
                    displayName = formatVoiceDisplayName(voice),
                    isFemaleLikely = isLikelyFemale(voice),
                    isNetworkRequired = voice.isNetworkConnectionRequired,
                )
            }

        val currentVoice = runCatching { engine.voice }.getOrNull()
        val fallback = if (!isAmharicReady) {
            "Amharic TTS voice data is not installed on this device. Responses in Amharic will still appear on screen with an English voice notice."
        } else {
            null
        }

        _status.value = TtsStatus(
            initialized = true,
            activeVoiceName = currentVoice?.let { formatVoiceDisplayName(it) } ?: "System Default Female",
            activeVoiceLocale = currentVoice?.locale?.toLanguageTag() ?: Locale.US.toLanguageTag(),
            isAmharicAvailable = isAmharicReady,
            availableVoices = mapped,
            fallbackMessage = fallback,
        )
    }

    private fun resolveEnglishFemaleVoice(engine: TextToSpeech, selectedName: String?): Voice? {
        val voices = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        if (voices.isEmpty()) return null

        if (!selectedName.isNullOrBlank()) {
            voices.firstOrNull { it.name == selectedName }?.let { return it }
        }

        val englishVoices = voices.filter { it.locale.language.lowercase() == "en" }
        if (englishVoices.isEmpty()) return null

        return englishVoices
            .sortedWith(
                compareByDescending<Voice> { isLikelyFemale(it) }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenByDescending { it.locale.country.equals("US", ignoreCase = true) || it.locale.country.equals("GB", ignoreCase = true) }
                    .thenByDescending { it.quality },
            )
            .firstOrNull()
    }

    private fun findAmharicVoice(engine: TextToSpeech): Voice? {
        val voices = runCatching { engine.voices.orEmpty().toList() }.getOrDefault(emptyList())
        return voices
            .filter { it.locale.language.lowercase() == "am" }
            .sortedWith(
                compareByDescending<Voice> { isLikelyFemale(it) }
                    .thenBy { it.isNetworkConnectionRequired },
            )
            .firstOrNull()
    }

    private fun isLikelyFemale(voice: Voice): Boolean {
        val lower = voice.name.lowercase()
        val features = runCatching { voice.features.orEmpty() }.getOrDefault(emptySet())
            .joinToString(" ").lowercase()
        val combined = "$lower $features"

        val maleHints = listOf("male", "-iom", "-tpd", "-rjs", "daniel", "david", "mark", "george", "matthew", "alex", "fred")
        val femaleHints = listOf(
            "female", "-sfg", "-iog", "-iol", "-tpc", "-tpf", "-gba", "-gbc", "-ena",
            "samantha", "zira", "aria", "ava", "karen", "victoria", "moira", "tessa",
            "emma", "amy", "joanna", "salli", "f1", "f2", "woman",
        )
        if (femaleHints.any { combined.contains(it) }) return true
        if (maleHints.any { combined.contains(it) }) return false
        return false
    }

    private fun formatVoiceDisplayName(voice: Voice): String {
        val localeLabel = voice.locale.displayName
        val tag = when {
            isLikelyFemale(voice) -> "Female"
            else -> "Standard"
        }
        val mode = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
        val shortCode = voice.name.substringAfterLast("-").take(8)
        return "$localeLabel · $tag ($shortCode, $mode)"
    }
}

package com.example.services

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.domain.SpeechCapabilities
import com.example.permissions.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpeechRecognizerManager(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String, List<String>) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onErrorNotice: (code: Int, message: String, fatal: Boolean) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDeviceInstance = false
    private var activeSession = false
    private var shouldBeListening = false
    private var activeLocaleTag = "en-US"
    private var preferOffline = true
    private var restartDelayMs = 450L
    private var consecutiveErrors = 0
    private var restartRunnable: Runnable? = null

    private val _capabilities = MutableStateFlow(inspectCapabilities(context))
    val capabilities: StateFlow<SpeechCapabilities> = _capabilities.asStateFlow()

    fun refreshCapabilities() {
        _capabilities.value = inspectCapabilities(context)
    }

    fun startListening(
        localeTag: String,
        preferOffline: Boolean,
        idleBackoffMs: Long = 650L,
    ) {
        mainHandler.post {
            this.activeLocaleTag = localeTag
            this.preferOffline = preferOffline
            this.restartDelayMs = idleBackoffMs
            this.shouldBeListening = true

            if (!PermissionHelper.isGranted(context, Manifest.permission.RECORD_AUDIO)) {
                shouldBeListening = false
                onErrorNotice(
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                    "Microphone permission is required to listen for voice commands.",
                    true,
                )
                return@post
            }

            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                shouldBeListening = false
                onErrorNotice(
                    -1,
                    "No speech recognition provider is available on this device.",
                    true,
                )
                return@post
            }

            if (activeSession) return@post
            cancelPendingRestart()
            beginSession()
        }
    }

    fun updateSessionParameters(localeTag: String, preferOffline: Boolean, idleBackoffMs: Long) {
        mainHandler.post {
            val changedEngine = this.preferOffline != preferOffline
            this.activeLocaleTag = localeTag
            this.preferOffline = preferOffline
            this.restartDelayMs = idleBackoffMs
            if (changedEngine) {
                destroyInternal()
                if (shouldBeListening) {
                    scheduleRestart(250L)
                }
            }
        }
    }

    fun pauseListening() {
        mainHandler.post {
            shouldBeListening = false
            cancelPendingRestart()
            stopInternal()
            onRmsChanged(0f)
        }
    }

    fun destroy() {
        mainHandler.post {
            shouldBeListening = false
            cancelPendingRestart()
            destroyInternal()
            onRmsChanged(0f)
        }
    }

    private fun beginSession() {
        if (!shouldBeListening || activeSession) return

        val wantOnDevice = preferOffline &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

        if (recognizer == null || usingOnDeviceInstance != wantOnDevice) {
            destroyInternal()
            recognizer = runCatching {
                if (wantOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    usingOnDeviceInstance = true
                    SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                } else {
                    usingOnDeviceInstance = false
                    SpeechRecognizer.createSpeechRecognizer(context)
                }
            }.getOrElse {
                usingOnDeviceInstance = false
                runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            }
            recognizer?.setRecognitionListener(listener)
        }

        val currentRecognizer = recognizer ?: run {
            onErrorNotice(-2, "Unable to initialize Android SpeechRecognizer.", true)
            shouldBeListening = false
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLocaleTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
        }

        activeSession = true
        runCatching {
            currentRecognizer.startListening(intent)
        }.onFailure {
            activeSession = false
            destroyInternal()
            scheduleRestart(1200L)
        }
    }

    private fun stopInternal() {
        activeSession = false
        runCatching { recognizer?.cancel() }
    }

    private fun destroyInternal() {
        activeSession = false
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun cancelPendingRestart() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
    }

    private fun scheduleRestart(delayMs: Long) {
        if (!shouldBeListening) return
        cancelPendingRestart()
        val runnable = Runnable {
            restartRunnable = null
            if (shouldBeListening && !activeSession) {
                beginSession()
            }
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs.coerceAtLeast(250L))
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            consecutiveErrors = 0
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            // Normalize typical speech RMS dB (-2..10) to 0..1
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            onRmsChanged(normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            onRmsChanged(0f)
        }

        override fun onError(error: Int) {
            activeSession = false
            onRmsChanged(0f)

            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                -> {
                    // Normal silence/timeout cycle: restart calmly to conserve battery
                    consecutiveErrors = 0
                    scheduleRestart(restartDelayMs)
                }

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    shouldBeListening = false
                    onErrorNotice(error, "Microphone permission denied.", true)
                }

                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
                -> {
                    val prev = activeLocaleTag
                    if (prev != "en-US") {
                        activeLocaleTag = "en-US"
                        onErrorNotice(
                            error,
                            "Offline recognition for $prev is unavailable on this device. Falling back to English.",
                            false,
                        )
                        scheduleRestart(700L)
                    } else {
                        onErrorNotice(error, "Speech language pack is unavailable on this device.", false)
                        scheduleRestart(2500L)
                    }
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                SpeechRecognizer.ERROR_CLIENT,
                -> {
                    consecutiveErrors++
                    destroyInternal()
                    val backoff = (1000L * consecutiveErrors.coerceAtMost(4)).coerceAtLeast(1000L)
                    scheduleRestart(backoff)
                }

                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                -> {
                    consecutiveErrors++
                    val message = if (preferOffline) {
                        "On-device speech pack not ready. Install offline voice data in device settings."
                    } else {
                        "Speech recognition network error. Retrying..."
                    }
                    if (consecutiveErrors == 1 || consecutiveErrors % 4 == 0) {
                        onErrorNotice(error, message, false)
                    }
                    val backoff = (1500L * consecutiveErrors.coerceAtMost(5))
                    scheduleRestart(backoff)
                }

                else -> {
                    consecutiveErrors++
                    val backoff = (900L * consecutiveErrors.coerceAtMost(5))
                    scheduleRestart(backoff)
                }
            }
        }

        override fun onResults(results: Bundle?) {
            activeSession = false
            onRmsChanged(0f)
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val primary = matches.firstOrNull().orEmpty()
            if (primary.isNotBlank()) {
                consecutiveErrors = 0
                onFinalResult(primary, matches)
            }
            if (shouldBeListening) {
                scheduleRestart(restartDelayMs)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = matches.firstOrNull().orEmpty()
            if (text.isNotBlank()) {
                onPartialResult(text)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    companion object {
        fun inspectCapabilities(context: Context): SpeechCapabilities {
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }
                    .getOrDefault(false)
            } else {
                false
            }
            val label = when {
                !available -> "Unavailable"
                onDevice -> "On-Device Ready"
                else -> "System Recognizer"
            }
            val limitation = when {
                !available -> "Install a speech recognition engine (e.g. Google Speech Services) to enable hands-free listening."
                !onDevice -> "Dedicated on-device recognizer not detected. Offline mode uses EXTRA_PREFER_OFFLINE when supported by your provider."
                else -> null
            }
            return SpeechCapabilities(
                isRecognitionAvailable = available,
                isOnDeviceAvailable = onDevice,
                activeRecognizerLabel = label,
                limitationMessage = limitation,
            )
        }
    }
}

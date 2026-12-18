package com.example.domain

/**
 * Local, zero-cloud wake phrase detector supporting English and Amharic phrases
 * along with minor SpeechRecognizer phonetic variations.
 */
object WakeWordDetector {

    private val englishWakePhrases = listOf(
        "hey jarvis",
        "hey jarviz",
        "hey jarvys",
        "hey jervis",
        "hey jarves",
        "hello jarvis",
        "hello jarviz",
        "hi jarvis",
        "ok jarvis",
        "okay jarvis",
        "jarvis",
        "jarviz",
        "jarvys",
        "jervis",
        "jarves",
    )

    private val amharicWakePhrases = listOf(
        "ሄይ ጃርቪስ",
        "ሰላም ጃርቪስ",
        "ሃይ ጃርቪስ",
        "ጃርቪስ",
        "ጃርቪዝ",
    )

    private val cleanupRegex = Regex("[,.!?;:،።፣]+")
    private val whitespaceRegex = Regex("\\s+")
    private val ethiopicRegex = Regex("[\\u1200-\\u137F]")

    fun detect(rawText: String, preferredLanguage: JarvisLanguage = JarvisLanguage.AUTO): WakeDetectionResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return WakeDetectionResult(detected = false)

        val normalized = normalize(trimmed)
        val hasEthiopic = ethiopicRegex.containsMatchIn(normalized)

        // Check Amharic wake phrases first if Ethiopic characters are present
        if (hasEthiopic) {
            for (phrase in amharicWakePhrases) {
                val match = extractAfterPhrase(normalized, phrase)
                if (match != null) {
                    return WakeDetectionResult(
                        detected = true,
                        wakePhrase = phrase,
                        trailingCommand = match,
                        language = DetectedLanguage.AMHARIC,
                    )
                }
            }
        }

        for (phrase in englishWakePhrases) {
            val match = extractAfterPhrase(normalized, phrase)
            if (match != null) {
                val trailingHasEthiopic = ethiopicRegex.containsMatchIn(match)
                val lang = when {
                    trailingHasEthiopic -> DetectedLanguage.AMHARIC
                    preferredLanguage == JarvisLanguage.AMHARIC && match.isEmpty() -> DetectedLanguage.AMHARIC
                    else -> DetectedLanguage.ENGLISH
                }
                return WakeDetectionResult(
                    detected = true,
                    wakePhrase = phrase,
                    trailingCommand = match,
                    language = lang,
                )
            }
        }

        return WakeDetectionResult(detected = false)
    }

    fun isSleepPhrase(rawText: String): Boolean {
        val normalized = normalize(rawText)
        return normalized.contains("sleep jarvis") ||
            normalized.contains("go to sleep") ||
            normalized.contains("stop listening") ||
            normalized.contains("ተኛ") ||
            normalized.contains("አዳምጥ አቁም") ||
            normalized.contains("ማዳመጥ አቁም")
    }

    fun detectLanguage(rawText: String, preferred: JarvisLanguage): DetectedLanguage {
        if (ethiopicRegex.containsMatchIn(rawText)) return DetectedLanguage.AMHARIC
        return when (preferred) {
            JarvisLanguage.AMHARIC -> DetectedLanguage.AMHARIC
            JarvisLanguage.ENGLISH -> DetectedLanguage.ENGLISH
            JarvisLanguage.AUTO -> DetectedLanguage.ENGLISH
        }
    }

    private fun extractAfterPhrase(normalized: String, phrase: String): String? {
        if (normalized == phrase) return ""
        val escaped = Regex.escape(phrase)
        val pattern = Regex("^(?:.*\\s)?$escaped(?:\\s+(.*))?$")
        val match = pattern.find(normalized) ?: return null
        val trailing = match.groupValues.getOrNull(1)?.trim().orEmpty()
        return trailing
    }

    fun normalize(input: String): String {
        return input
            .lowercase()
            .replace(cleanupRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }
}

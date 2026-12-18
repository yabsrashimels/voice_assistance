package com.example.domain

/**
 * Fully offline English and Amharic command parser with context-aware handling
 * for call confirmations and duplicate contact disambiguation.
 */
object CommandParser {

    fun parse(
        rawText: String,
        preferredLanguage: JarvisLanguage = JarvisLanguage.AUTO,
        awaitingConfirmation: Boolean = false,
        awaitingDisambiguation: Boolean = false,
    ): CommandIntent {
        val trimmed = rawText.trim()
        val lang = WakeWordDetector.detectLanguage(trimmed, preferredLanguage)
        if (trimmed.isEmpty()) return CommandIntent.Unknown("", lang)

        val normalized = WakeWordDetector.normalize(trimmed)

        // Handle active confirmation / disambiguation prompts first
        if (awaitingConfirmation) {
            if (isYes(normalized)) return CommandIntent.ConfirmYes(lang)
            if (isNo(normalized)) return CommandIntent.ConfirmNo(lang)
        }

        if (awaitingDisambiguation) {
            if (isNo(normalized)) return CommandIntent.ConfirmNo(lang)
            parseOptionIndex(normalized)?.let { index ->
                return CommandIntent.SelectOption(index = index, label = trimmed, language = lang)
            }
            if (normalized.isNotBlank() && !isSleepCommand(normalized) && !isStopCommand(normalized)) {
                return CommandIntent.SelectOption(index = null, label = trimmed, language = lang)
            }
        }

        // System sleep & stop commands
        if (isStopCommand(normalized)) return CommandIntent.StopListening(lang)
        if (isSleepCommand(normalized)) return CommandIntent.Sleep(lang)

        // Flashlight commands
        if (isFlashlightOn(normalized)) return CommandIntent.Flashlight(turnOn = true, language = lang)
        if (isFlashlightOff(normalized)) return CommandIntent.Flashlight(turnOn = false, language = lang)

        // Volume commands
        if (isVolumeUp(normalized)) return CommandIntent.VolumeChange(increase = true, language = lang)
        if (isVolumeDown(normalized)) return CommandIntent.VolumeChange(increase = false, language = lang)

        // Basic conversational & info commands
        if (isTimeQuery(normalized)) return CommandIntent.TimeQuery(lang)
        if (isDateQuery(normalized)) return CommandIntent.DateQuery(lang)
        if (isGoodMorning(normalized)) return CommandIntent.GoodMorning(lang)
        if (isGoodNight(normalized)) return CommandIntent.GoodNight(lang)
        if (isHowAreYou(normalized)) return CommandIntent.HowAreYou(lang)
        if (isThankYou(normalized)) return CommandIntent.ThankYou(lang)
        if (isHello(normalized)) return CommandIntent.Hello(lang)

        // App launching commands
        parseAppCommand(normalized)?.let { app ->
            return CommandIntent.OpenApp(app = app, language = lang)
        }

        // Calling commands (number or contact name)
        parseCallTarget(trimmed, normalized)?.let { target ->
            val cleanedTarget = target.trim()
            return if (EthiopianPhoneParser.looksLikePhoneNumber(cleanedTarget)) {
                CommandIntent.CallNumber(rawNumber = cleanedTarget, language = lang)
            } else {
                CommandIntent.CallContact(queryName = cleanedTarget, language = lang)
            }
        }

        return CommandIntent.Unknown(rawText = trimmed, language = lang)
    }

    private fun isTimeQuery(text: String): Boolean {
        return text.contains("what time") ||
            text.contains("what's the time") ||
            text.contains("whats the time") ||
            text.contains("tell me the time") ||
            text.contains("current time") ||
            text == "time" ||
            text.contains("ሰዓቱ ስንት") ||
            text.contains("ስንት ሰዓት") ||
            text.contains("ሰዓት ንገረኝ") ||
            text == "ሰዓት"
    }

    private fun isDateQuery(text: String): Boolean {
        return text.contains("today's date") ||
            text.contains("todays date") ||
            text.contains("what date") ||
            text.contains("what is the date") ||
            text.contains("what's the date") ||
            text.contains("whats the date") ||
            text.contains("what day is today") ||
            text.contains("what's today") ||
            text == "date" ||
            text.contains("ዛሬ ቀኑ") ||
            text.contains("የዛሬ ቀን") ||
            text.contains("ቀኑ ስንት") ||
            text.contains("ዛሬ ስንት") ||
            text == "ቀን"
    }

    private fun isHello(text: String): Boolean {
        return text == "hello" ||
            text == "hi" ||
            text == "hey" ||
            text.startsWith("hello jarvis") ||
            text.startsWith("hi jarvis") ||
            text.startsWith("hey jarvis") ||
            text == "ሰላም" ||
            text.startsWith("ሰላም ጃርቪስ") ||
            text == "ሃይ" ||
            text == "ሄይ"
    }

    private fun isHowAreYou(text: String): Boolean {
        return text.contains("how are you") ||
            text.contains("how's it going") ||
            text.contains("how do you do") ||
            text.contains("እንዴት ነሽ") ||
            text.contains("እንዴት ነህ") ||
            text.contains("ደህና ነሽ") ||
            text.contains("ደህና ነህ")
    }

    private fun isThankYou(text: String): Boolean {
        return text.contains("thank you") ||
            text == "thanks" ||
            text.contains("thanks jarvis") ||
            text.contains("አመሰግናለሁ") ||
            text.contains("እናመሰግናለን")
    }

    private fun isGoodMorning(text: String): Boolean {
        return text.contains("good morning") ||
            text.contains("እንደምን አደርክ") ||
            text.contains("እንደምን አደርሽ") ||
            text.contains("እንደምን አደሩ")
    }

    private fun isGoodNight(text: String): Boolean {
        return text.contains("good night") ||
            text.contains("goodnight") ||
            text.contains("ደህና እደር") ||
            text.contains("ደህና እደሪ") ||
            text.contains("ደህና እደሩ")
    }

    private fun isFlashlightOn(text: String): Boolean {
        val mentionsLight = text.contains("flashlight") || text.contains("torch") || text.contains("light")
        val mentionsAmharicLight = text.contains("ባትሪ") || text.contains("መብራት") || text.contains("ፍላሽ")
        return (mentionsLight && (text.contains("turn on") || text.contains("switch on") || text.startsWith("on ") || text.contains("enable") || text.contains("open"))) ||
            (mentionsAmharicLight && (text.contains("አብራ") || text.contains("ክፈት")))
    }

    private fun isFlashlightOff(text: String): Boolean {
        val mentionsLight = text.contains("flashlight") || text.contains("torch") || text.contains("light")
        val mentionsAmharicLight = text.contains("ባትሪ") || text.contains("መብራት") || text.contains("ፍላሽ")
        return (mentionsLight && (text.contains("turn off") || text.contains("switch off") || text.contains("disable") || text.contains("close"))) ||
            (mentionsAmharicLight && (text.contains("አጥፋ") || text.contains("ዝጋ")))
    }

    private fun isVolumeUp(text: String): Boolean {
        val hasVol = text.contains("volume") || text.contains("sound")
        val hasAmVol = text.contains("ድምጽ") || text.contains("ድምፅ")
        return (hasVol && (text.contains("increase") || text.contains("up") || text.contains("raise") || text.contains("louder") || text.contains("higher"))) ||
            text == "louder" ||
            (hasAmVol && (text.contains("ጨምር") || text.contains("ከፍ") || text.contains("አንሳ")))
    }

    private fun isVolumeDown(text: String): Boolean {
        val hasVol = text.contains("volume") || text.contains("sound")
        val hasAmVol = text.contains("ድምጽ") || text.contains("ድምፅ")
        return (hasVol && (text.contains("decrease") || text.contains("down") || text.contains("lower") || text.contains("quieter") || text.contains("reduce"))) ||
            text == "quieter" ||
            (hasAmVol && (text.contains("ቀንስ") || text.contains("ዝቅ") || text.contains("ዝግ")))
    }

    private fun isStopCommand(text: String): Boolean {
        return text.contains("stop listening") ||
            text.contains("pause listening") ||
            text.contains("stop jarvis") ||
            text.contains("ማዳመጥ አቁም") ||
            text.contains("አዳምጥ አቁም") ||
            text.contains("አቁም")
    }

    private fun isSleepCommand(text: String): Boolean {
        return text.contains("sleep jarvis") ||
            text.contains("go to sleep") ||
            text == "sleep" ||
            text.contains("ተኛ") ||
            text.contains("ጃርቪስ ተኛ")
    }

    private fun isYes(text: String): Boolean {
        val tokens = listOf(
            "yes", "yeah", "yep", "sure", "okay", "ok", "confirm", "call",
            "go ahead", "do it", "proceed", "please call",
            "አዎ", "እሺ", "ደውል", "አረጋግጥ", "ቀጥል", "ጥሩ",
        )
        return tokens.any { text == it || text.startsWith("$it ") }
    }

    private fun isNo(text: String): Boolean {
        val tokens = listOf(
            "no", "nope", "cancel", "stop", "don't", "dont", "never mind",
            "nevermind", "abort", "wait", "no thanks",
            "አይ", "ተወው", "ሰርዝ", "አትደውል", "ይቅር", "አቁም",
        )
        return tokens.any { text == it || text.startsWith("$it ") }
    }

    private fun parseOptionIndex(text: String): Int? {
        return when {
            text == "1" || text.contains("first") || text.contains("one") || text.contains("አንደኛ") || text.contains("አንድ") -> 0
            text == "2" || text.contains("second") || text.contains("two") || text.contains("ሁለተኛ") || text.contains("ሁለት") -> 1
            text == "3" || text.contains("third") || text.contains("three") || text.contains("ሶስተኛ") || text.contains("ሦስተኛ") -> 2
            text == "4" || text.contains("fourth") || text.contains("four") || text.contains("አራተኛ") -> 3
            else -> null
        }
    }

    private fun parseAppCommand(text: String): SupportedApp? {
        val hasOpenVerb = text.contains("open") ||
            text.contains("launch") ||
            text.contains("start") ||
            text.contains("ክፈት") ||
            text.contains("ክፈቺ") ||
            text.contains("ጀምር")

        if (!hasOpenVerb) return null

        return when {
            text.contains("youtube") || text.contains("you tube") || text.contains("ዩቲዩብ") -> SupportedApp.YOUTUBE
            text.contains("whatsapp") || text.contains("what's app") || text.contains("whats app") || text.contains("ዋትስአፕ") -> SupportedApp.WHATSAPP
            text.contains("facebook") || text.contains("face book") || text.contains("ፌስቡክ") -> SupportedApp.FACEBOOK
            text.contains("settings") || text.contains("setting") || text.contains("ሴቲንግስ") || text.contains("ቅንብሮች") -> SupportedApp.SETTINGS
            text.contains("chrome") || text.contains("browser") || text.contains("ክሮም") -> SupportedApp.CHROME
            text.contains("calculator") || text.contains("calc") || text.contains("ካልኩሌተር") || text.contains("ማስያ") -> SupportedApp.CALCULATOR
            else -> null
        }
    }

    private fun parseCallTarget(original: String, normalized: String): String? {
        // English patterns: "call mom", "phone dad", "dial 0912345678", "call to mom"
        val englishRegex = Regex("^(?:please\\s+)?(?:call|phone|dial|ring)(?:\\s+to)?\\s+(.+)$", RegexOption.IGNORE_CASE)
        englishRegex.find(normalized)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotBlank()) return target
        }

        // Also handle trailing "call" inside longer sentence: "can you call mom"
        val embeddedRegex = Regex("(?:can you|could you|please)\\s+(?:call|phone|dial)\\s+(.+)$", RegexOption.IGNORE_CASE)
        embeddedRegex.find(normalized)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotBlank()) return target
        }

        // Amharic patterns: "ደውል ለእናት", "ለእናት ደውል", "ደውይ ለ 0912345678", "ስልክ ደውል ለዳንኤል"
        val cleaned = original.replace(Regex("[,.!?;:،።፣]+"), " ").replace(Regex("\\s+"), " ").trim()
        val amPrefixRegex = Regex("^(?:ስልክ\\s+)?(?:ደውል|ደውይ|ደውልልኝ|ደውይልኝ)(?:\\s+ለ|\\s+ወደ)?\\s*(.+)$")
        amPrefixRegex.find(cleaned)?.let { match ->
            val target = match.groupValues[1].removePrefix("ለ").trim()
            if (target.isNotBlank()) return target
        }

        val amSuffixRegex = Regex("^(?:ለ|ወደ)\\s*(.+?)\\s+(?:ደውል|ደውይ|ደውልልኝ|ደውይልኝ)$")
        amSuffixRegex.find(cleaned)?.let { match ->
            val target = match.groupValues[1].trim()
            if (target.isNotBlank()) return target
        }

        return null
    }
}

package com.example.domain

/**
 * Generates short, natural, friendly female-persona responses in English and Amharic.
 */
object JarvisResponder {

    fun wakeGreeting(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Yes! What can I help you with?"
            DetectedLanguage.AMHARIC -> "አዎ! በምን ልርዳዎት?"
        }
    }

    fun timeResponse(formattedTime: String, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "It is $formattedTime."
            DetectedLanguage.AMHARIC -> "አሁን ሰዓቱ $formattedTime ነው።"
        }
    }

    fun dateResponse(formattedDate: String, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Today is $formattedDate."
            DetectedLanguage.AMHARIC -> "ዛሬ $formattedDate ነው።"
        }
    }

    fun hello(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Hello! I'm right here whenever you need me."
            DetectedLanguage.AMHARIC -> "ሰላም! ሁሌም እዚህ ነኝ። በምን ልርዳዎት?"
        }
    }

    fun howAreYou(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "I'm doing great, thank you. How can I help?"
            DetectedLanguage.AMHARIC -> "ደህና ነኝ፣ አመሰግናለሁ። በምን ልርዳዎት?"
        }
    }

    fun thankYou(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "You're very welcome!"
            DetectedLanguage.AMHARIC -> "ምንም አይደል!"
        }
    }

    fun goodMorning(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Good morning! Wishing you a wonderful day."
            DetectedLanguage.AMHARIC -> "እንደምን አደሩ! መልካም ቀን ይሁንልዎት።"
        }
    }

    fun goodNight(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Good night! Sleep well."
            DetectedLanguage.AMHARIC -> "ደህና እደሩ! መልካም እንቅልፍ።"
        }
    }

    fun openingApp(app: SupportedApp, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Opening ${app.displayName}."
            DetectedLanguage.AMHARIC -> "${app.amharicName} እየከፈትኩ ነው።"
        }
    }

    fun appNotFound(app: SupportedApp, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "I couldn't find ${app.displayName} installed on your phone."
            DetectedLanguage.AMHARIC -> "${app.amharicName} በስልክዎ ላይ አልተገኘም።"
        }
    }

    fun flashlightResult(turnOn: Boolean, success: Boolean, lang: DetectedLanguage): String {
        return if (success) {
            when (lang) {
                DetectedLanguage.ENGLISH -> if (turnOn) "Flashlight is on." else "Flashlight is off."
                DetectedLanguage.AMHARIC -> if (turnOn) "ባትሪው በርቷል።" else "ባትሪው ጠፍቷል።"
            }
        } else {
            when (lang) {
                DetectedLanguage.ENGLISH -> "Sorry, I couldn't control the flashlight right now."
                DetectedLanguage.AMHARIC -> "ይቅርታ፣ አሁን ባትሪውን መቆጣጠር አልቻልኩም።"
            }
        }
    }

    fun volumeResult(increase: Boolean, percent: Int, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> if (increase) "Volume increased to $percent percent." else "Volume decreased to $percent percent."
            DetectedLanguage.AMHARIC -> if (increase) "ድምጹ ወደ $percent በመቶ ጨምሯል።" else "ድምጹ ወደ $percent በመቶ ቀንሷል።"
        }
    }

    fun stopListening(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Okay, I've stopped listening."
            DetectedLanguage.AMHARIC -> "እሺ፣ ማዳመጥ አቁሜያለሁ።"
        }
    }

    fun goingToSleep(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Going to sleep. Say Hey Jarvis anytime to wake me."
            DetectedLanguage.AMHARIC -> "እየተኛሁ ነው። እኔን ለመቀስቀስ ሄይ ጃርቪስ ይበሉ።"
        }
    }

    fun contactsPermissionRequired(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "I need contacts permission to look up names. Please grant it first."
            DetectedLanguage.AMHARIC -> "ስሞችን ለመፈለግ የኮንታክት ፈቃድ ያስፈልገኛል። እባክዎ መጀመሪያ ይፍቀዱ።"
        }
    }

    fun contactNotFound(name: String, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "I couldn't find $name in your contacts."
            DetectedLanguage.AMHARIC -> "$name በስልክ ማውጫዎ ውስጥ አልተገኘም።"
        }
    }

    fun askCallConfirmation(label: String, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Should I call $label? Say yes to confirm or no to cancel."
            DetectedLanguage.AMHARIC -> "ወደ $label ልደውል? ለማረጋገጥ አዎ፣ ለመሰረዝ አይ ይበሉ።"
        }
    }

    fun askDuplicateContacts(name: String, matches: List<ContactMatch>, lang: DetectedLanguage): String {
        val options = matches.take(3).mapIndexed { idx, c ->
            "${idx + 1}: ${c.displayName} (${c.numberTypeLabel})"
        }.joinToString(", ")
        return when (lang) {
            DetectedLanguage.ENGLISH -> "I found ${matches.size} matches for $name: $options. Which one should I call?"
            DetectedLanguage.AMHARIC -> "ለ $name ${matches.size} ተመሳሳይ ስሞች አግኝቻለሁ: $options። ወደ የትኛው ልደውል?"
        }
    }

    fun invalidPhoneNumber(raw: String, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "That doesn't look like a valid phone number: $raw."
            DetectedLanguage.AMHARIC -> "ትክክለኛ ስልክ ቁጥር አይመስልም: $raw።"
        }
    }

    fun callingNow(label: String, direct: Boolean, lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> if (direct) "Calling $label." else "Opening dialer for $label."
            DetectedLanguage.AMHARIC -> if (direct) "ወደ $label እየደወልኩ ነው።" else "የስልክ መደወያውን ለ $label እየከፈትኩ ነው።"
        }
    }

    fun callCancelled(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Call cancelled."
            DetectedLanguage.AMHARIC -> "ጥሪው ተሰርዟል።"
        }
    }

    fun callFailed(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Sorry, I couldn't place that call."
            DetectedLanguage.AMHARIC -> "ይቅርታ፣ ጥሪውን ማድረግ አልቻልኩም።"
        }
    }

    fun unknownCommand(lang: DetectedLanguage): String {
        return when (lang) {
            DetectedLanguage.ENGLISH -> "Sorry, I didn't catch that command. Try asking for the time, opening an app, or calling someone."
            DetectedLanguage.AMHARIC -> "ይቅርታ፣ ትዕዛዙን አልተረዳሁትም። ሰዓት፣ ቀን፣ አፕ መክፈት ወይም መደወል ይሞክሩ።"
        }
    }
}

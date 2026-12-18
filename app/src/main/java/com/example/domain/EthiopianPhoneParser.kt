package com.example.domain

data class ParsedPhoneNumber(
    val dialableNumber: String,
    val normalizedDigits: String,
    val displayFormatted: String,
    val isEthiopian: Boolean,
    val carrierHint: String? = null,
)

/**
 * Recognizes and formats Ethiopian local/international phone numbers
 * (Ethio Telecom 09xx, Safaricom Ethiopia 07xx, landlines 011xx, +251 / 00251)
 * as well as general phone numbers and spoken digit words.
 */
object EthiopianPhoneParser {

    private val wordToDigit = mapOf(
        "zero" to "0", "oh" to "0", "o" to "0", "ዜሮ" to "0",
        "one" to "1", "አንድ" to "1",
        "two" to "2", "to" to "2", "too" to "2", "ሁለት" to "2",
        "three" to "3", "ሶስት" to "3", "ሦስት" to "3",
        "four" to "4", "for" to "4", "አራት" to "4",
        "five" to "5", "አምስት" to "5",
        "six" to "6", "ስድስት" to "6",
        "seven" to "7", "ሰባት" to "7",
        "eight" to "8", "ስምንት" to "8",
        "nine" to "9", "ዘጠኝ" to "9",
        "plus" to "+", "ፕላስ" to "+",
    )

    private val directNumberRegex = Regex("^\\+?[0-9][0-9\\s\\-()]{5,18}$")

    fun parse(rawInput: String): ParsedPhoneNumber? {
        val cleanedInput = rawInput.trim()
        if (cleanedInput.isEmpty()) return null

        val converted = convertSpokenDigits(cleanedInput)
        val compact = converted.replace(Regex("[\\s\\-().]"), "")

        if (!compact.matches(Regex("^\\+?[0-9]{6,15}$"))) {
            return null
        }

        val hasLeadingPlus = compact.startsWith("+")
        val digitsOnly = compact.removePrefix("+")

        // Normalize Ethiopian international prefix 00251 -> +251
        val normalized = when {
            digitsOnly.startsWith("00251") && digitsOnly.length in 13..14 -> "+251" + digitsOnly.substring(5)
            hasLeadingPlus && digitsOnly.startsWith("251") && digitsOnly.length in 11..12 -> "+251" + digitsOnly.substring(3)
            !hasLeadingPlus && digitsOnly.startsWith("251") && digitsOnly.length in 11..12 -> "+251" + digitsOnly.substring(3)
            else -> if (hasLeadingPlus) "+$digitsOnly" else digitsOnly
        }

        return buildResult(normalized)
    }

    fun looksLikePhoneNumber(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (directNumberRegex.matches(trimmed)) return true
        return parse(trimmed) != null
    }

    fun normalizeForComparison(rawNumber: String): String {
        val parsed = parse(rawNumber)
        if (parsed != null) {
            return parsed.normalizedDigits
        }
        return rawNumber.filter { it.isDigit() }
    }

    private fun convertSpokenDigits(input: String): String {
        val tokens = input.lowercase().trim().split(Regex("\\s+"))
        if (tokens.isEmpty()) return input

        // If every token is a digit/number string or spoken digit word, join directly
        val allNumericOrWord = tokens.all { token ->
            token.matches(Regex("^\\+?[0-9\\-()]+$")) || wordToDigit.containsKey(token)
        }
        return if (allNumericOrWord) {
            tokens.joinToString("") { token -> wordToDigit[token] ?: token }
        } else {
            input
        }
    }

    private fun buildResult(normalized: String): ParsedPhoneNumber {
        // Ethiopian mobile: 09xxxxxxxx or +2519xxxxxxxx (Ethio Telecom), 07xxxxxxxx or +2517xxxxxxxx (Safaricom)
        if (normalized.matches(Regex("^0[97][0-9]{8}$"))) {
            val carrier = if (normalized.startsWith("09")) "Ethio Telecom" else "Safaricom Ethiopia"
            val formatted = "${normalized.substring(0, 4)} ${normalized.substring(4, 7)} ${normalized.substring(7, 10)}"
            val intlDigits = "251" + normalized.substring(1)
            return ParsedPhoneNumber(
                dialableNumber = normalized,
                normalizedDigits = intlDigits,
                displayFormatted = formatted,
                isEthiopian = true,
                carrierHint = carrier,
            )
        }

        if (normalized.matches(Regex("^\\+251[97][0-9]{8}$"))) {
            val subscriber = normalized.substring(4)
            val carrier = if (subscriber.startsWith("9")) "Ethio Telecom" else "Safaricom Ethiopia"
            val formatted = "+251 ${subscriber.substring(0, 3)} ${subscriber.substring(3, 6)} ${subscriber.substring(6, 9)}"
            return ParsedPhoneNumber(
                dialableNumber = normalized,
                normalizedDigits = "251$subscriber",
                displayFormatted = formatted,
                isEthiopian = true,
                carrierHint = carrier,
            )
        }

        // Ethiopian landline (e.g. Addis Ababa 011xxxxxxx or +25111xxxxxxx)
        if (normalized.matches(Regex("^01[0-9]{8}$"))) {
            val formatted = "${normalized.substring(0, 3)} ${normalized.substring(3, 6)} ${normalized.substring(6, 10)}"
            return ParsedPhoneNumber(
                dialableNumber = normalized,
                normalizedDigits = "251" + normalized.substring(1),
                displayFormatted = formatted,
                isEthiopian = true,
                carrierHint = "Ethiopia Landline",
            )
        }

        if (normalized.matches(Regex("^\\+2511[0-9]{8}$"))) {
            val subscriber = normalized.substring(4)
            val formatted = "+251 ${subscriber.substring(0, 2)} ${subscriber.substring(2, 5)} ${subscriber.substring(5, 9)}"
            return ParsedPhoneNumber(
                dialableNumber = normalized,
                normalizedDigits = "251$subscriber",
                displayFormatted = formatted,
                isEthiopian = true,
                carrierHint = "Ethiopia Landline",
            )
        }

        // General international or local number
        val digits = normalized.filter { it.isDigit() }
        val spaced = if (normalized.startsWith("+") && digits.length >= 9) {
            "+" + digits.chunked(3).joinToString(" ")
        } else {
            normalized
        }
        return ParsedPhoneNumber(
            dialableNumber = normalized,
            normalizedDigits = digits,
            displayFormatted = spaced,
            isEthiopian = false,
            carrierHint = null,
        )
    }
}

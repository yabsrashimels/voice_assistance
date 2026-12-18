package com.example.domain

import com.example.utils.AppLaunchController
import com.example.utils.ContactsLookup
import com.example.utils.DeviceControlApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Executes parsed offline commands against real Android APIs while strictly enforcing
 * confirmation before placing any phone call.
 */
class CommandExecutor(
    private val contactsLookup: ContactsLookup,
    private val appLauncher: AppLaunchController,
    private val deviceController: DeviceControlApi,
    private val clockProvider: () -> Long = { System.currentTimeMillis() },
) {

    fun execute(
        intent: CommandIntent,
        pendingConfirmation: PendingConfirmation?,
        directCallPreference: Boolean,
    ): ExecutionResult {
        val lang = intent.language
        return when (intent) {
            is CommandIntent.TimeQuery -> {
                val formatted = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(clockProvider()))
                ExecutionResult(
                    speechText = JarvisResponder.timeResponse(formatted, lang),
                    displayText = JarvisResponder.timeResponse(formatted, lang),
                    commandLabel = "Time",
                    category = CommandCategory.BASIC,
                    succeeded = true,
                    language = lang,
                )
            }

            is CommandIntent.DateQuery -> {
                val formatted = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.ENGLISH).format(Date(clockProvider()))
                ExecutionResult(
                    speechText = JarvisResponder.dateResponse(formatted, lang),
                    displayText = JarvisResponder.dateResponse(formatted, lang),
                    commandLabel = "Date",
                    category = CommandCategory.BASIC,
                    succeeded = true,
                    language = lang,
                )
            }

            is CommandIntent.Hello -> ExecutionResult(
                speechText = JarvisResponder.hello(lang),
                displayText = JarvisResponder.hello(lang),
                commandLabel = "Greeting",
                category = CommandCategory.BASIC,
                succeeded = true,
                language = lang,
            )

            is CommandIntent.HowAreYou -> ExecutionResult(
                speechText = JarvisResponder.howAreYou(lang),
                displayText = JarvisResponder.howAreYou(lang),
                commandLabel = "Small Talk",
                category = CommandCategory.BASIC,
                succeeded = true,
                language = lang,
            )

            is CommandIntent.ThankYou -> ExecutionResult(
                speechText = JarvisResponder.thankYou(lang),
                displayText = JarvisResponder.thankYou(lang),
                commandLabel = "Thanks",
                category = CommandCategory.BASIC,
                succeeded = true,
                language = lang,
            )

            is CommandIntent.GoodMorning -> ExecutionResult(
                speechText = JarvisResponder.goodMorning(lang),
                displayText = JarvisResponder.goodMorning(lang),
                commandLabel = "Good Morning",
                category = CommandCategory.BASIC,
                succeeded = true,
                language = lang,
            )

            is CommandIntent.GoodNight -> ExecutionResult(
                speechText = JarvisResponder.goodNight(lang),
                displayText = JarvisResponder.goodNight(lang),
                commandLabel = "Good Night",
                category = CommandCategory.BASIC,
                succeeded = true,
                language = lang,
            )

            is CommandIntent.OpenApp -> {
                val launched = appLauncher.launch(intent.app)
                val msg = if (launched) {
                    JarvisResponder.openingApp(intent.app, lang)
                } else {
                    JarvisResponder.appNotFound(intent.app, lang)
                }
                ExecutionResult(
                    speechText = msg,
                    displayText = msg,
                    commandLabel = "Open ${intent.app.displayName}",
                    category = CommandCategory.APP,
                    succeeded = launched,
                    language = lang,
                )
            }

            is CommandIntent.Flashlight -> {
                val ok = deviceController.setFlashlight(intent.turnOn)
                val msg = JarvisResponder.flashlightResult(intent.turnOn, ok, lang)
                ExecutionResult(
                    speechText = msg,
                    displayText = msg,
                    commandLabel = if (intent.turnOn) "Flashlight On" else "Flashlight Off",
                    category = CommandCategory.DEVICE,
                    succeeded = ok,
                    language = lang,
                )
            }

            is CommandIntent.VolumeChange -> {
                val percent = deviceController.adjustVolume(intent.increase)
                val msg = JarvisResponder.volumeResult(intent.increase, percent, lang)
                ExecutionResult(
                    speechText = msg,
                    displayText = msg,
                    commandLabel = if (intent.increase) "Volume Up" else "Volume Down",
                    category = CommandCategory.DEVICE,
                    succeeded = true,
                    language = lang,
                )
            }

            is CommandIntent.StopListening -> ExecutionResult(
                speechText = JarvisResponder.stopListening(lang),
                displayText = JarvisResponder.stopListening(lang),
                commandLabel = "Stop Listening",
                category = CommandCategory.SYSTEM,
                succeeded = true,
                language = lang,
                nextState = AssistantState.PAUSED,
            )

            is CommandIntent.Sleep -> ExecutionResult(
                speechText = JarvisResponder.goingToSleep(lang),
                displayText = JarvisResponder.goingToSleep(lang),
                commandLabel = "Sleep",
                category = CommandCategory.SYSTEM,
                succeeded = true,
                language = lang,
                nextState = AssistantState.SLEEPING,
            )

            is CommandIntent.CallNumber -> prepareNumberCall(intent.rawNumber, directCallPreference, lang)

            is CommandIntent.CallContact -> prepareContactCall(intent.queryName, directCallPreference, lang)

            is CommandIntent.ConfirmYes -> handleConfirmYes(pendingConfirmation, lang)

            is CommandIntent.ConfirmNo -> ExecutionResult(
                speechText = JarvisResponder.callCancelled(lang),
                displayText = JarvisResponder.callCancelled(lang),
                commandLabel = "Call Cancelled",
                category = CommandCategory.CALL,
                succeeded = true,
                language = lang,
                nextState = AssistantState.LISTENING_FOR_WAKE,
                pendingConfirmation = null,
            )

            is CommandIntent.SelectOption -> handleDisambiguationChoice(intent, pendingConfirmation, directCallPreference)

            is CommandIntent.Unknown -> ExecutionResult(
                speechText = JarvisResponder.unknownCommand(lang),
                displayText = JarvisResponder.unknownCommand(lang),
                commandLabel = "Unrecognized",
                category = CommandCategory.UNKNOWN,
                succeeded = false,
                language = lang,
            )
        }
    }

    private fun prepareNumberCall(
        rawNumber: String,
        directCallPreference: Boolean,
        lang: DetectedLanguage,
    ): ExecutionResult {
        val parsed = EthiopianPhoneParser.parse(rawNumber)
            ?: return ExecutionResult(
                speechText = JarvisResponder.invalidPhoneNumber(rawNumber, lang),
                displayText = JarvisResponder.invalidPhoneNumber(rawNumber, lang),
                commandLabel = "Invalid Number",
                category = CommandCategory.CALL,
                succeeded = false,
                language = lang,
            )

        val useDirect = directCallPreference && deviceController.canDirectCall()
        val msg = JarvisResponder.askCallConfirmation(parsed.displayFormatted, lang)
        return ExecutionResult(
            speechText = msg,
            displayText = msg,
            commandLabel = "Confirm Call",
            category = CommandCategory.CALL,
            succeeded = true,
            language = lang,
            nextState = AssistantState.AWAITING_CONFIRMATION,
            pendingConfirmation = PendingConfirmation.ConfirmCall(
                displayName = null,
                phoneNumber = parsed.dialableNumber,
                displayFormattedNumber = parsed.displayFormatted,
                carrierHint = parsed.carrierHint,
                useDirectCall = useDirect,
                language = lang,
            ),
        )
    }

    private fun prepareContactCall(
        queryName: String,
        directCallPreference: Boolean,
        lang: DetectedLanguage,
    ): ExecutionResult {
        if (!contactsLookup.hasPermission()) {
            val msg = JarvisResponder.contactsPermissionRequired(lang)
            return ExecutionResult(
                speechText = msg,
                displayText = msg,
                commandLabel = "Contacts Permission",
                category = CommandCategory.CALL,
                succeeded = false,
                language = lang,
            )
        }

        val matches = contactsLookup.findContacts(queryName)
        if (matches.isEmpty()) {
            val msg = JarvisResponder.contactNotFound(queryName, lang)
            return ExecutionResult(
                speechText = msg,
                displayText = msg,
                commandLabel = "Contact Not Found",
                category = CommandCategory.CALL,
                succeeded = false,
                language = lang,
            )
        }

        if (matches.size == 1) {
            return buildConfirmCallForContact(matches.first(), directCallPreference, lang)
        }

        val limited = matches.take(4)
        val msg = JarvisResponder.askDuplicateContacts(queryName, limited, lang)
        return ExecutionResult(
            speechText = msg,
            displayText = msg,
            commandLabel = "Choose Contact",
            category = CommandCategory.CALL,
            succeeded = true,
            language = lang,
            nextState = AssistantState.AWAITING_CONFIRMATION,
            pendingConfirmation = PendingConfirmation.DisambiguateContacts(
                queryName = queryName,
                matches = limited,
                language = lang,
            ),
        )
    }

    private fun buildConfirmCallForContact(
        contact: ContactMatch,
        directCallPreference: Boolean,
        lang: DetectedLanguage,
    ): ExecutionResult {
        val parsed = EthiopianPhoneParser.parse(contact.phoneNumber)
        val formatted = parsed?.displayFormatted ?: contact.phoneNumber
        val label = "${contact.displayName} at $formatted"
        val useDirect = directCallPreference && deviceController.canDirectCall()
        val msg = JarvisResponder.askCallConfirmation(label, lang)
        return ExecutionResult(
            speechText = msg,
            displayText = msg,
            commandLabel = "Confirm Call",
            category = CommandCategory.CALL,
            succeeded = true,
            language = lang,
            nextState = AssistantState.AWAITING_CONFIRMATION,
            pendingConfirmation = PendingConfirmation.ConfirmCall(
                displayName = contact.displayName,
                phoneNumber = parsed?.dialableNumber ?: contact.phoneNumber,
                displayFormattedNumber = formatted,
                carrierHint = parsed?.carrierHint ?: contact.carrierHint,
                useDirectCall = useDirect,
                language = lang,
            ),
        )
    }

    private fun handleDisambiguationChoice(
        intent: CommandIntent.SelectOption,
        pending: PendingConfirmation?,
        directCallPreference: Boolean,
    ): ExecutionResult {
        val disambig = pending as? PendingConfirmation.DisambiguateContacts
            ?: return ExecutionResult(
                speechText = JarvisResponder.unknownCommand(intent.language),
                displayText = JarvisResponder.unknownCommand(intent.language),
                commandLabel = "Unrecognized",
                category = CommandCategory.UNKNOWN,
                succeeded = false,
                language = intent.language,
            )

        val chosen = when {
            intent.index != null && intent.index in disambig.matches.indices -> disambig.matches[intent.index]
            else -> {
                val query = intent.label.trim().lowercase()
                disambig.matches.firstOrNull { match ->
                    match.displayName.lowercase().contains(query) ||
                        match.numberTypeLabel.lowercase().contains(query)
                }
            }
        }

        if (chosen == null) {
            val msg = JarvisResponder.askDuplicateContacts(disambig.queryName, disambig.matches, intent.language)
            return ExecutionResult(
                speechText = msg,
                displayText = msg,
                commandLabel = "Choose Contact",
                category = CommandCategory.CALL,
                succeeded = false,
                language = intent.language,
                nextState = AssistantState.AWAITING_CONFIRMATION,
                pendingConfirmation = disambig,
            )
        }

        return buildConfirmCallForContact(chosen, directCallPreference, intent.language)
    }

    private fun handleConfirmYes(
        pending: PendingConfirmation?,
        lang: DetectedLanguage,
    ): ExecutionResult {
        val call = pending as? PendingConfirmation.ConfirmCall
            ?: return ExecutionResult(
                speechText = JarvisResponder.callCancelled(lang),
                displayText = JarvisResponder.callCancelled(lang),
                commandLabel = "No Pending Call",
                category = CommandCategory.CALL,
                succeeded = false,
                language = lang,
            )

        val label = call.displayName ?: call.displayFormattedNumber
        val placed = deviceController.placeCall(call.phoneNumber, call.useDirectCall)
        val msg = if (placed) {
            JarvisResponder.callingNow(label, call.useDirectCall, lang)
        } else {
            JarvisResponder.callFailed(lang)
        }

        return ExecutionResult(
            speechText = msg,
            displayText = msg,
            commandLabel = if (placed) "Call $label" else "Call Failed",
            category = CommandCategory.CALL,
            succeeded = placed,
            language = lang,
            nextState = AssistantState.LISTENING_FOR_WAKE,
            pendingConfirmation = null,
        )
    }
}

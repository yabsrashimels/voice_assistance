package com.example

import com.example.domain.AssistantState
import com.example.domain.CommandExecutor
import com.example.domain.CommandIntent
import com.example.domain.CommandParser
import com.example.domain.ContactMatch
import com.example.domain.DetectedLanguage
import com.example.domain.EthiopianPhoneParser
import com.example.domain.JarvisLanguage
import com.example.domain.PendingConfirmation
import com.example.domain.SupportedApp
import com.example.domain.WakeWordDetector
import com.example.utils.AppLaunchController
import com.example.utils.ContactsLookup
import com.example.utils.DeviceControlApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class JarvisEngineTest {

    private class FakeContactsLookup(
        private val allowed: Boolean = true,
        private val entries: List<ContactMatch> = emptyList(),
    ) : ContactsLookup {
        override fun hasPermission(): Boolean = allowed
        override fun findContacts(queryName: String): List<ContactMatch> {
            if (!allowed) return emptyList()
            val q = queryName.lowercase()
            return entries.filter { it.displayName.lowercase().contains(q) }
        }
    }

    private class FakeAppLauncher(
        private val installed: Set<SupportedApp> = SupportedApp.entries.toSet(),
    ) : AppLaunchController {
        val launchedApps = mutableListOf<SupportedApp>()
        override fun launch(app: SupportedApp): Boolean {
            return if (app in installed) {
                launchedApps.add(app)
                true
            } else {
                false
            }
        }
    }

    private class FakeDeviceController(
        private val torchSuccess: Boolean = true,
        private val directCallAllowed: Boolean = true,
    ) : DeviceControlApi {
        var lastFlashState: Boolean? = null
        var lastVolumeIncrease: Boolean? = null
        var lastCalledNumber: String? = null
        var lastUsedDirectCall: Boolean? = null

        override fun setFlashlight(enabled: Boolean): Boolean {
            if (!torchSuccess) return false
            lastFlashState = enabled
            return true
        }

        override fun adjustVolume(increase: Boolean): Int {
            lastVolumeIncrease = increase
            return if (increase) 75 else 25
        }

        override fun placeCall(phoneNumber: String, useDirectCall: Boolean): Boolean {
            lastCalledNumber = phoneNumber
            lastUsedDirectCall = useDirectCall
            return true
        }

        override fun canDirectCall(): Boolean = directCallAllowed
    }

    @Test
    fun wakeWordDetectsEnglishVariantsAndInlineCommand() {
        val exact = WakeWordDetector.detect("Hey Jarvis")
        assertTrue(exact.detected)
        assertEquals("", exact.trailingCommand)
        assertEquals(DetectedLanguage.ENGLISH, exact.language)

        val hello = WakeWordDetector.detect("Hello Jarvis")
        assertTrue(hello.detected)

        val single = WakeWordDetector.detect("Jarvis")
        assertTrue(single.detected)

        val inline = WakeWordDetector.detect("Hey Jarvis, call Mom")
        assertTrue(inline.detected)
        assertEquals("call mom", inline.trailingCommand)
    }

    @Test
    fun wakeWordDetectsAmharicPhrases() {
        val res = WakeWordDetector.detect("ሄይ ጃርቪስ")
        assertTrue(res.detected)
        assertEquals(DetectedLanguage.AMHARIC, res.language)

        val inline = WakeWordDetector.detect("ሰላም ጃርቪስ ሰዓቱ ስንት ነው")
        assertTrue(inline.detected)
        assertEquals(DetectedLanguage.AMHARIC, inline.language)
        assertTrue(inline.trailingCommand.contains("ሰዓቱ"))
    }

    @Test
    fun ethiopianPhoneNumbersParseAndFormatCorrectly() {
        val localEthio = EthiopianPhoneParser.parse("0912345678")
        assertNotNull(localEthio)
        assertTrue(localEthio!!.isEthiopian)
        assertEquals("Ethio Telecom", localEthio.carrierHint)
        assertEquals("0912 345 678", localEthio.displayFormatted)
        assertEquals("251912345678", localEthio.normalizedDigits)

        val intlEthio = EthiopianPhoneParser.parse("+251 912 345 678")
        assertNotNull(intlEthio)
        assertTrue(intlEthio!!.isEthiopian)
        assertEquals("+251 912 345 678", intlEthio.displayFormatted)
        assertEquals("251912345678", intlEthio.normalizedDigits)

        val safaricom = EthiopianPhoneParser.parse("00251711223344")
        assertNotNull(safaricom)
        assertEquals("Safaricom Ethiopia", safaricom!!.carrierHint)
        assertEquals("+251 711 223 344", safaricom.displayFormatted)

        val spoken = EthiopianPhoneParser.parse("zero nine one two three four five six seven eight")
        assertNotNull(spoken)
        assertEquals("0912345678", spoken!!.dialableNumber)
    }

    @Test
    fun parsesEnglishAndAmharicBasicCommands() {
        assertTrue(CommandParser.parse("What time is it?") is CommandIntent.TimeQuery)
        assertTrue(CommandParser.parse("What's today's date?") is CommandIntent.DateQuery)
        assertTrue(CommandParser.parse("Hello Jarvis") is CommandIntent.Hello)
        assertTrue(CommandParser.parse("How are you?") is CommandIntent.HowAreYou)
        assertTrue(CommandParser.parse("Thank you") is CommandIntent.ThankYou)
        assertTrue(CommandParser.parse("Good morning") is CommandIntent.GoodMorning)
        assertTrue(CommandParser.parse("Good night") is CommandIntent.GoodNight)

        val amTime = CommandParser.parse("ሰዓቱ ስንት ነው?", JarvisLanguage.AUTO)
        assertTrue(amTime is CommandIntent.TimeQuery)
        assertEquals(DetectedLanguage.AMHARIC, amTime.language)

        val amDate = CommandParser.parse("ዛሬ ቀኑ ስንት ነው?", JarvisLanguage.AUTO)
        assertTrue(amDate is CommandIntent.DateQuery)
        assertEquals(DetectedLanguage.AMHARIC, amDate.language)
    }

    @Test
    fun parsesAndExecutesAppCommandsIncludingNotInstalled() {
        val launcher = FakeAppLauncher(installed = setOf(SupportedApp.YOUTUBE, SupportedApp.SETTINGS))
        val executor = CommandExecutor(FakeContactsLookup(), launcher, FakeDeviceController())

        val openYt = CommandParser.parse("Open YouTube")
        val ytResult = executor.execute(openYt, null, directCallPreference = false)
        assertTrue(ytResult.succeeded)
        assertEquals("Opening YouTube.", ytResult.speechText)
        assertEquals(listOf(SupportedApp.YOUTUBE), launcher.launchedApps)

        val openWa = CommandParser.parse("Open WhatsApp")
        val waResult = executor.execute(openWa, null, directCallPreference = false)
        assertFalse(waResult.succeeded)
        assertTrue(waResult.speechText.contains("WhatsApp"))
    }

    @Test
    fun contactCallHandlesPermissionDenialAndDuplicateDisambiguationAndConfirmation() {
        val deniedExecutor = CommandExecutor(
            FakeContactsLookup(allowed = false),
            FakeAppLauncher(),
            FakeDeviceController(),
        )
        val deniedResult = deniedExecutor.execute(
            CommandParser.parse("Call Mom"),
            null,
            directCallPreference = false,
        )
        assertFalse(deniedResult.succeeded)
        assertTrue(deniedResult.speechText.contains("permission", ignoreCase = true))

        val contacts = listOf(
            ContactMatch("1", "Mom Mobile", "0911223344", "251911223344", "Mobile", "Ethio Telecom"),
            ContactMatch("2", "Mom Home", "0115551234", "251115551234", "Home", "Ethiopia Landline"),
        )
        val device = FakeDeviceController(directCallAllowed = true)
        val executor = CommandExecutor(FakeContactsLookup(true, contacts), FakeAppLauncher(), device)

        // Step 1: Ask which Mom
        val dupResult = executor.execute(CommandParser.parse("Call Mom"), null, directCallPreference = true)
        assertTrue(dupResult.pendingConfirmation is PendingConfirmation.DisambiguateContacts)
        assertNull(device.lastCalledNumber)

        // Step 2: Select option 1 -> asks explicit confirmation before calling
        val pickIntent = CommandParser.parse("the first one", awaitingDisambiguation = true)
        val confirmPrompt = executor.execute(pickIntent, dupResult.pendingConfirmation, directCallPreference = true)
        assertTrue(confirmPrompt.pendingConfirmation is PendingConfirmation.ConfirmCall)
        assertNull(device.lastCalledNumber)

        // Step 3: Cancel -> never calls
        val cancelIntent = CommandParser.parse("No", awaitingConfirmation = true)
        val cancelled = executor.execute(cancelIntent, confirmPrompt.pendingConfirmation, directCallPreference = true)
        assertNull(cancelled.pendingConfirmation)
        assertNull(device.lastCalledNumber)

        // Step 4: Confirm -> places call
        val yesIntent = CommandParser.parse("Yes", awaitingConfirmation = true)
        val called = executor.execute(yesIntent, confirmPrompt.pendingConfirmation, directCallPreference = true)
        assertTrue(called.succeeded)
        assertEquals("0911223344", device.lastCalledNumber)
        assertEquals(true, device.lastUsedDirectCall)
    }

    @Test
    fun numberCallRequiresConfirmationBeforeDialing() {
        val device = FakeDeviceController(directCallAllowed = false)
        val executor = CommandExecutor(FakeContactsLookup(), FakeAppLauncher(), device)

        val parsed = CommandParser.parse("call 0912345678")
        assertTrue(parsed is CommandIntent.CallNumber)

        val confirmReq = executor.execute(parsed, null, directCallPreference = true)
        assertEquals(AssistantState.AWAITING_CONFIRMATION, confirmReq.nextState)
        assertNull(device.lastCalledNumber)

        val yes = executor.execute(CommandIntent.ConfirmYes(DetectedLanguage.ENGLISH), confirmReq.pendingConfirmation, true)
        assertTrue(yes.succeeded)
        assertEquals("0912345678", device.lastCalledNumber)
        assertEquals(false, device.lastUsedDirectCall)
    }

    @Test
    fun flashlightVolumeSleepStopAndClockCommandsWork() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.DECEMBER, 18, 20, 30, 0)
        }
        val device = FakeDeviceController()
        val executor = CommandExecutor(
            FakeContactsLookup(),
            FakeAppLauncher(),
            device,
            clockProvider = { cal.timeInMillis },
        )

        val timeRes = executor.execute(CommandParser.parse("What time is it?"), null, false)
        assertTrue(timeRes.speechText.contains("8:30"))

        val dateRes = executor.execute(CommandParser.parse("What's today's date?"), null, false)
        assertTrue(dateRes.speechText.contains("December"))

        val onRes = executor.execute(CommandParser.parse("Turn on flashlight"), null, false)
        assertTrue(onRes.succeeded)
        assertEquals(true, device.lastFlashState)

        val offRes = executor.execute(CommandParser.parse("Turn off flashlight"), null, false)
        assertTrue(offRes.succeeded)
        assertEquals(false, device.lastFlashState)

        val upRes = executor.execute(CommandParser.parse("Increase volume"), null, false)
        assertTrue(upRes.succeeded)
        assertEquals(true, device.lastVolumeIncrease)

        val downRes = executor.execute(CommandParser.parse("Decrease volume"), null, false)
        assertTrue(downRes.succeeded)
        assertEquals(false, device.lastVolumeIncrease)

        val sleepRes = executor.execute(CommandParser.parse("Sleep Jarvis"), null, false)
        assertEquals(AssistantState.SLEEPING, sleepRes.nextState)

        val stopRes = executor.execute(CommandParser.parse("Stop listening"), null, false)
        assertEquals(AssistantState.PAUSED, stopRes.nextState)
    }
}

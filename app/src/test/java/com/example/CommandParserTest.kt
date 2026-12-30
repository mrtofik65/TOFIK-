package com.example

import com.example.assistant.CommandParser
import com.example.assistant.SettingsSection
import com.example.assistant.VoiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesWakeWordAndYouTubeOpen() {
        assertEquals(VoiceCommand.OpenYouTube, CommandParser.parse("Hey Tofik, YouTube kholo."))
        assertEquals(VoiceCommand.OpenYouTube, CommandParser.parse("हे तौफीक यूट्यूब खोलो"))
    }

    @Test
    fun parsesYouTubeSongSearch() {
        val cmd1 = CommandParser.parse("YouTube par gana chalao.")
        assertTrue(cmd1 is VoiceCommand.SearchYouTube)
        val cmd2 = CommandParser.parse("YouTube par Arijit Singh songs chalao")
        assertTrue(cmd2 is VoiceCommand.SearchYouTube)
        assertTrue((cmd2 as VoiceCommand.SearchYouTube).query.contains("Arijit Singh", ignoreCase = true))
    }

    @Test
    fun parsesWhatsAppOpen() {
        assertEquals(VoiceCommand.OpenWhatsApp, CommandParser.parse("WhatsApp kholo."))
        assertEquals(VoiceCommand.OpenWhatsApp, CommandParser.parse("व्हाट्सऐप खोलो"))
    }

    @Test
    fun parsesCallingCommandsInHindiAndEnglish() {
        val papa = CommandParser.parse("Papa ko call lagao.")
        assertEquals(VoiceCommand.CallContact("Papa"), papa)

        val hindiPapa = CommandParser.parse("पापा को कॉल लगाओ")
        assertEquals(VoiceCommand.CallContact("पापा"), hindiPapa)

        val num = CommandParser.parse("Call 9876543210")
        assertEquals(VoiceCommand.CallContact("9876543210"), num)
    }

    @Test
    fun parsesCallConfirmationResponses() {
        assertEquals(VoiceCommand.ConfirmYes, CommandParser.parse("Haan call kar do", awaitingCallConfirmation = true))
        assertEquals(VoiceCommand.ConfirmYes, CommandParser.parse("हाँ", awaitingCallConfirmation = true))
        assertEquals(VoiceCommand.ConfirmNo, CommandParser.parse("Nahi mat karo", awaitingCallConfirmation = true))
        assertEquals(VoiceCommand.ConfirmNo, CommandParser.parse("Cancel", awaitingCallConfirmation = true))
    }

    @Test
    fun parsesTorchOnAndOff() {
        assertEquals(VoiceCommand.TorchOn, CommandParser.parse("Torch on karo."))
        assertEquals(VoiceCommand.TorchOff, CommandParser.parse("Torch off karo."))
        assertEquals(VoiceCommand.TorchOn, CommandParser.parse("टॉर्च चालू करो"))
        assertEquals(VoiceCommand.TorchOff, CommandParser.parse("टॉर्च बंद करो"))
    }

    @Test
    fun parsesSettingsTimeDate() {
        assertEquals(VoiceCommand.OpenSettings(SettingsSection.GENERAL), CommandParser.parse("Mobile settings kholo."))
        assertEquals(VoiceCommand.OpenSettings(SettingsSection.WIFI), CommandParser.parse("WiFi settings kholo"))
        assertEquals(VoiceCommand.TellTime, CommandParser.parse("Time batao."))
        assertEquals(VoiceCommand.TellDate, CommandParser.parse("Aaj ki date batao."))
    }

    @Test
    fun routesGeneralQuestionsToAi() {
        val cmd = CommandParser.parse("Bharat ki rajdhani kya hai?")
        assertTrue(cmd is VoiceCommand.AiQuery)
    }
}

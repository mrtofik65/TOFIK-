package com.example

import com.example.assistant.CommandParser
import com.example.assistant.MediaAction
import com.example.assistant.SettingsSection
import com.example.assistant.VoiceCommand
import com.example.assistant.VolumeAction
import com.example.service.ScrollDirection
import com.example.service.SystemNavAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesWakeWordAndYouTubeOpen() {
        assertEquals(VoiceCommand.OpenYouTube, CommandParser.parse("Hey Tofik, YouTube kholo."))
        assertEquals(VoiceCommand.OpenYouTube, CommandParser.parse("हे तौफीक यूट्यूब खोलो"))
    }

    @Test
    fun parsesYouTubeMusicAndMediaControls() {
        assertEquals(VoiceCommand.OpenYouTubeMusic, CommandParser.parse("YouTube Music kholo"))
        val ytMusicSearch = CommandParser.parse("YouTube Music par Arijit Singh chalao")
        assertTrue(ytMusicSearch is VoiceCommand.PlayYouTubeMusic)
        assertTrue((ytMusicSearch as VoiceCommand.PlayYouTubeMusic).query.contains("Arijit Singh", ignoreCase = true))

        assertEquals(VoiceCommand.MediaControl(MediaAction.NEXT), CommandParser.parse("Next song"))
        assertEquals(VoiceCommand.MediaControl(MediaAction.PREVIOUS), CommandParser.parse("Pichla gaana"))
        assertEquals(VoiceCommand.MediaControl(MediaAction.PAUSE), CommandParser.parse("Gaana roko"))
    }

    @Test
    fun parsesAccessibilityScreenCommands() {
        assertEquals(VoiceCommand.ScrollScreen(ScrollDirection.DOWN), CommandParser.parse("Neeche scroll karo"))
        assertEquals(VoiceCommand.ScrollScreen(ScrollDirection.UP), CommandParser.parse("Upar scroll karo"))
        assertEquals(VoiceCommand.SystemNavigate(SystemNavAction.BACK), CommandParser.parse("Back jao"))
        assertEquals(VoiceCommand.SystemNavigate(SystemNavAction.HOME), CommandParser.parse("Home jao"))
        assertEquals(VoiceCommand.SystemNavigate(SystemNavAction.RECENTS), CommandParser.parse("Recent apps"))

        val tapCmd = CommandParser.parse("Search par tap karo")
        assertEquals(VoiceCommand.TapScreenText("Search"), tapCmd)

        val typeCmd = CommandParser.parse("Type karo Hello Tofik")
        assertEquals(VoiceCommand.TypeScreenText("Hello Tofik"), typeCmd)
    }

    @Test
    fun detectsSensitiveTapLabels() {
        assertTrue(CommandParser.isSensitiveTapLabel("Send"))
        assertTrue(CommandParser.isSensitiveTapLabel("Pay Now"))
        assertTrue(CommandParser.isSensitiveTapLabel("Delete Account"))
        assertTrue(CommandParser.isSensitiveTapLabel("भेजें"))
        assertFalse(CommandParser.isSensitiveTapLabel("Search"))
        assertFalse(CommandParser.isSensitiveTapLabel("Settings"))
    }

    @Test
    fun parsesAnyInstalledAppLaunch() {
        assertEquals(VoiceCommand.OpenWhatsApp, CommandParser.parse("WhatsApp kholo."))
        assertEquals(VoiceCommand.OpenApp("Instagram"), CommandParser.parse("Instagram kholo"))
        assertEquals(VoiceCommand.OpenApp("Camera"), CommandParser.parse("Open Camera"))
        assertEquals(VoiceCommand.OpenApp("Calculator"), CommandParser.parse("Calculator kholo"))
    }

    @Test
    fun parsesVolumeAndTorchCommands() {
        assertEquals(VoiceCommand.TorchOn, CommandParser.parse("Torch on karo."))
        assertEquals(VoiceCommand.TorchOff, CommandParser.parse("Torch off karo."))
        assertEquals(VoiceCommand.AdjustVolume(VolumeAction.UP), CommandParser.parse("Volume badhao"))
        assertEquals(VoiceCommand.AdjustVolume(VolumeAction.DOWN), CommandParser.parse("Awaaz kam karo"))
        assertEquals(VoiceCommand.AdjustVolume(VolumeAction.MUTE), CommandParser.parse("Mute karo"))
        assertEquals(VoiceCommand.SetVolumePercent(70), CommandParser.parse("Volume 70 percent karo"))
    }

    @Test
    fun parsesCallingAndSafetyConfirmation() {
        assertEquals(VoiceCommand.CallContact("Papa"), CommandParser.parse("Papa ko call lagao."))
        assertEquals(VoiceCommand.CallContact("पापा"), CommandParser.parse("पापा को कॉल लगाओ"))
        assertEquals(VoiceCommand.CallContact("9876543210"), CommandParser.parse("Call 9876543210"))

        assertEquals(VoiceCommand.ConfirmYes, CommandParser.parse("Haan call kar do", awaitingConfirmation = true))
        assertEquals(VoiceCommand.ConfirmYes, CommandParser.parse("हाँ", awaitingConfirmation = true))
        assertEquals(VoiceCommand.ConfirmNo, CommandParser.parse("Nahi mat karo", awaitingConfirmation = true))
        assertEquals(VoiceCommand.ConfirmNo, CommandParser.parse("Cancel", awaitingConfirmation = true))
    }

    @Test
    fun parsesExpandedSettingsTimeDateAndAiFallback() {
        assertEquals(VoiceCommand.OpenSettings(SettingsSection.GENERAL), CommandParser.parse("Mobile settings kholo."))
        assertEquals(VoiceCommand.OpenSettings(SettingsSection.DISPLAY), CommandParser.parse("Display settings kholo"))
        assertEquals(VoiceCommand.OpenSettings(SettingsSection.ACCESSIBILITY), CommandParser.parse("Accessibility settings kholo"))
        assertEquals(VoiceCommand.TellTime, CommandParser.parse("Time batao."))
        assertEquals(VoiceCommand.TellDate, CommandParser.parse("Aaj ki date batao."))
        assertTrue(CommandParser.parse("Bharat ki rajdhani kya hai?") is VoiceCommand.AiQuery)
    }
}

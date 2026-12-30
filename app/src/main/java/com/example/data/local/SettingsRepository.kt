package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tofikDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tofik_ai_preferences"
)

enum class LanguageMode(val label: String, val localeTag: String) {
    AUTO("HI + EN", "hi-IN"),
    HINDI("Hindi", "hi-IN"),
    ENGLISH("English", "en-IN")
}

data class AssistantSettings(
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val continuousConversation: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val requireCallConfirmation: Boolean = true,
    val selectedVoiceName: String = "",
    val speechRate: Float = 0.98f,
    val speechPitch: Float = 1.05f
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val CONTINUOUS_CONVERSATION = booleanPreferencesKey("continuous_conversation")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val AUTO_SPEAK_REPLIES = booleanPreferencesKey("auto_speak_replies")
        val REQUIRE_CALL_CONFIRMATION = booleanPreferencesKey("require_call_confirmation")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
    }

    val settingsFlow: Flow<AssistantSettings> = context.tofikDataStore.data.map { prefs ->
        val langName = prefs[Keys.LANGUAGE_MODE] ?: LanguageMode.AUTO.name
        val lang = runCatching { LanguageMode.valueOf(langName) }.getOrDefault(LanguageMode.AUTO)
        AssistantSettings(
            languageMode = lang,
            continuousConversation = prefs[Keys.CONTINUOUS_CONVERSATION] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK_REPLIES] ?: true,
            requireCallConfirmation = prefs[Keys.REQUIRE_CALL_CONFIRMATION] ?: true,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME] ?: "",
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 0.98f).coerceIn(0.6f, 1.6f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.05f).coerceIn(0.7f, 1.4f)
        )
    }

    suspend fun setLanguageMode(mode: LanguageMode) {
        context.tofikDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setContinuousConversation(enabled: Boolean) {
        context.tofikDataStore.edit { it[Keys.CONTINUOUS_CONVERSATION] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.tofikDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.tofikDataStore.edit { it[Keys.AUTO_SPEAK_REPLIES] = enabled }
    }

    suspend fun setSelectedVoiceName(voiceName: String) {
        context.tofikDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = voiceName }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.tofikDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.tofikDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.4f) }
    }
}
